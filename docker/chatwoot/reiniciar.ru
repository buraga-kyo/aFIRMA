require_relative '/app/config/environment'
require 'fileutils'
require 'securerandom'
require 'tempfile'

arquivo_chave = '/reinicio-chatwoot/chave'
unless File.file?(arquivo_chave)
  Tempfile.create('chave-', File.dirname(arquivo_chave)) do |temporario|
    temporario.write(SecureRandom.hex(32))
    temporario.flush
    File.chmod(0o400, temporario.path)
    File.rename(temporario.path, arquivo_chave)
  end
end

chave = File.read(arquivo_chave)
raise 'Chave de reinício inválida' unless chave.match?(/\A[0-9a-f]{64}\z/)

run lambda { |pedido|
  cabecalhos = { 'cache-control' => 'no-store' }
  next [404, cabecalhos, []] unless pedido['REQUEST_METHOD'] == 'POST' && pedido['PATH_INFO'] == '/reiniciar'

  recebida = pedido.fetch('HTTP_X_AFIRMA_REINICIO', '')
  next [403, cabecalhos, []] unless ActiveSupport::SecurityUtils.secure_compare(chave, recebida)

  configuracao = ActiveRecord::Base.connection_db_config.configuration_hash
  destino_local = Rails.env.production? && configuracao[:host] == 'chatwoot-postgres' &&
                  configuracao[:database] == 'chatwoot' && ENV['REDIS_URL'] == 'redis://redis:6379/1'
  next [503, cabecalhos, []] unless destino_local

  begin
    ActiveRecord::Base.connection_pool.with_connection do |banco|
      banco.transaction do
        banco.execute("SET LOCAL lock_timeout = '5s'")
        tabelas = banco.tables - %w[ar_internal_metadata schema_migrations spatial_ref_sys]
        raise 'Esquema do Chatwoot indisponível' unless %w[users accounts installation_configs].all? { |tabela| tabelas.include?(tabela) }

        nomes = tabelas.map { |tabela| banco.quote_table_name(tabela) }.join(', ')
        banco.execute("TRUNCATE TABLE #{nomes} RESTART IDENTITY")
        ConfigLoader.new.process
      end
    end

    Dir.children('/app/storage').each do |nome|
      FileUtils.remove_entry_secure(File.join('/app/storage', nome))
    end

    Redis.new(url: ENV.fetch('REDIS_URL')).flushdb
    Redis::Alfred.set(Redis::Alfred::CHATWOOT_INSTALLATION_ONBOARDING, true)
    [204, cabecalhos, []]
  rescue StandardError => erro
    warn "Falha ao reiniciar Chatwoot (#{erro.class})"
    [503, cabecalhos, []]
  end
}
