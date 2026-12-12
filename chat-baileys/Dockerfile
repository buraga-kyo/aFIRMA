FROM node:22-slim
RUN apt-get update && apt-get install -y --no-install-recommends git ca-certificates \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY package.json package-lock.json ./
RUN git config --global url."https://github.com/".insteadOf ssh://git@github.com/ \
    && npm ci --omit=dev
COPY *.cjs ./
RUN mkdir /dados && chown node:node /dados
USER node
CMD ["node", "servidor.cjs"]
