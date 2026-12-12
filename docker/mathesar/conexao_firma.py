"""Configura a conexão gerenciada da FIRMA no Mathesar local."""

import os
import secrets

from django.apps import AppConfig
from django.contrib.auth import get_user_model
from django.db import transaction

HOST = "postgres"
PORTA = 5432
BANCO = "afirma_dev"
PAPEL = "afirma_mathesar_global"


def vincular_administrador(sender=None, request=None, user=None, **kwargs):
    from mathesar.models.base import ConfiguredRole, Database, UserDatabaseRoleMap

    administrador = get_user_model().objects.filter(is_superuser=True, is_active=True).order_by("id").first()
    if administrador is None or (user is not None and user.pk != administrador.pk):
        return

    banco = Database.objects.filter(name=BANCO, server__host=HOST, server__port=PORTA).first()
    if banco is None:
        return
    papel = ConfiguredRole.objects.get(name=PAPEL, server=banco.server)
    UserDatabaseRoleMap.objects.update_or_create(
        user=administrador, database=banco, defaults={"server": banco.server, "configured_role": papel}
    )


class ConexaoFirmaConfig(AppConfig):
    name = "conexao_firma"

    def ready(self):
        from django.contrib.auth.signals import user_logged_in

        user_logged_in.connect(vincular_administrador, dispatch_uid="afirma_vincular_mathesar")


def preparar():
    import django
    import psycopg
    from django.core.management import call_command
    from psycopg import sql

    django.setup()
    call_command("migrate", interactive=False)
    from db.sql.install import install
    from mathesar import __version__
    from mathesar.models.base import ConfiguredRole, Database, Server

    with transaction.atomic():
        servidor, _ = Server.objects.get_or_create(host=HOST, port=PORTA)
        banco, _ = Database.objects.get_or_create(name=BANCO, server=servidor, defaults={"nickname": "FIRMA"})
        papel, _ = ConfiguredRole.objects.get_or_create(
            name=PAPEL, server=servidor, defaults={"password": secrets.token_urlsafe(32)}
        )
        with psycopg.connect(
            host=HOST, port=PORTA, dbname=BANCO, user="afirma_dev",
            password=os.environ["AFIRMA_POSTGRES_SENHA"], connect_timeout=5,
        ) as conexao:
            conexao.execute("SELECT pg_advisory_xact_lock(300, 2)")
            sql_instalado = conexao.execute(
                "SELECT to_regprocedure('msar.get_table_info(regnamespace)') IS NOT NULL"
            ).fetchone()[0]
            if not sql_instalado or banco.last_confirmed_sql_version != __version__:
                for tabela in ("expr_templates", "top_level_domains"):
                    tipo = conexao.execute(
                        "SELECT relkind::text FROM pg_class WHERE oid=to_regclass(%s)", (f"msar.{tabela}",)
                    ).fetchone()
                    if tipo == ("v",):
                        conexao.execute(sql.SQL("DROP VIEW {}").format(sql.Identifier("msar", tabela)))
                install(conexao)

            # O Mathesar apenas consulta estes dados estáticos. As visões mantêm a consulta
            # disponível sem adicionar tabelas físicas à base da FIRMA.
            for tabela, colunas in (
                ("expr_templates", sql.SQL("expr_key text, expr_template text")),
                ("top_level_domains", sql.SQL("tld text")),
            ):
                tipo = conexao.execute(
                    "SELECT relkind::text FROM pg_class WHERE oid=to_regclass(%s)", (f"msar.{tabela}",)
                ).fetchone()
                if tipo != ("r",):
                    continue
                nome = sql.Identifier("msar", tabela)
                objetos = conexao.execute(sql.SQL("""
                    SELECT coalesce(jsonb_agg(to_jsonb(objeto))::text, '[]') FROM {} objeto
                    """).format(nome)).fetchone()[0]
                conexao.execute(sql.SQL("DROP TABLE {}").format(nome))
                conexao.execute(sql.SQL("""
                    CREATE VIEW {} AS SELECT * FROM pg_catalog.jsonb_to_recordset({}::jsonb) AS objeto({})
                    """).format(nome, sql.Literal(objetos), colunas))
                conexao.execute(sql.SQL("GRANT SELECT ON {} TO PUBLIC").format(nome))

            existe = conexao.execute("SELECT 1 FROM pg_roles WHERE rolname = %s", (PAPEL,)).fetchone()
            if not existe:
                conexao.execute(sql.SQL("CREATE ROLE {}").format(sql.Identifier(PAPEL)))
            conexao.execute(sql.SQL("""
                ALTER ROLE {} LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS PASSWORD {}
                """).format(sql.Identifier(PAPEL), sql.Literal(papel.password)))
            conexao.execute("""
                GRANT USAGE ON SCHEMA public TO afirma_mathesar_global;
                REVOKE ALL ON TABLE public."GLOBAL" FROM afirma_mathesar_global;
                GRANT SELECT ("GlobalId", "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario",
                              "GlobalUsuarioLogin"),
                      UPDATE ("GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario")
                ON public."GLOBAL" TO afirma_mathesar_global;
                """)
            # A interface do Mathesar usa a lista da tabela para abrir a grade.
            # As operações continuam sujeitas às permissões reais de cada coluna.
            conexao.execute("""
                CREATE OR REPLACE FUNCTION msar.list_table_privileges_for_current_role(tab_id regclass)
                RETURNS jsonb LANGUAGE SQL STABLE RETURNS NULL ON NULL INPUT SECURITY INVOKER AS $$
                    SELECT coalesce(jsonb_agg(privilegio), '[]'::jsonb)
                    FROM unnest(ARRAY['SELECT','INSERT','UPDATE','DELETE','TRUNCATE','REFERENCES','TRIGGER'])
                        AS permissao(privilegio)
                    WHERE pg_catalog.has_table_privilege(tab_id, privilegio)
                       OR CASE WHEN current_user = 'afirma_mathesar_global' AND tab_id = 'public."GLOBAL"'::regclass
                                        AND privilegio IN ('SELECT','UPDATE')
                               THEN pg_catalog.has_any_column_privilege(tab_id, privilegio)
                               ELSE false END;
                $$;
                """)
        banco.last_confirmed_sql_version = __version__
        banco.save(update_fields=["last_confirmed_sql_version"])
        vincular_administrador()
    print("Conexão FIRMA configurada no Mathesar.")


if __name__ == "__main__":
    preparar()
