FROM node:22-bookworm-slim
RUN corepack enable && corepack prepare pnpm@9.15.4 --activate
ADD https://codeload.github.com/arikchakma/maily.to/tar.gz/12436cef3af005a818ffe576003599910de5808b /tmp/maily.tar.gz
WORKDIR /app
RUN tar -xzf /tmp/maily.tar.gz --strip-components=1 \
    && pnpm install --frozen-lockfile
ARG MAILY_URL_PUBLICA=http://localhost:3202
ARG MAILY_SUPABASE_URL
ARG MAILY_SUPABASE_CHAVE_PUBLICA
ENV VITE_APP_URL=${MAILY_URL_PUBLICA} \
    VITE_SUPABASE_URL=${MAILY_SUPABASE_URL} \
    VITE_SUPABASE_ANON_KEY=${MAILY_SUPABASE_CHAVE_PUBLICA}
RUN sed -i '/import { vercelPreset }/d; /presets: \[vercelPreset()\]/d' apps/web/react-router.config.ts \
    && pnpm exec turbo run build --filter=@maily-to/web \
    && npm install --prefix /servidor --no-audit --no-fund @react-router/serve@7.6.0
WORKDIR /app/apps/web
ENV NODE_ENV=production HOST=0.0.0.0 PORT=3000
CMD ["/servidor/node_modules/.bin/react-router-serve", "./build/server/index.js"]
