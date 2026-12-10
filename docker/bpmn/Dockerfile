FROM node:22-bookworm-slim AS build
ADD https://codeload.github.com/bpmn-io/bpmn-js-examples/tar.gz/99b83fceb25b37dd54ba555fbb0da425a8743732 /tmp/bpmn.tar.gz
WORKDIR /app
RUN tar -xzf /tmp/bpmn.tar.gz --strip-components=2 --wildcards '*/modeler/*'
RUN npm install --no-audit --no-fund
COPY docker/bpmn/afirma.js src/afirma.js
RUN printf "\nimport { integrarRegra } from './afirma.js';\nif (new URLSearchParams(window.location.search).has('regra')) integrarRegra(modeler);\n" >> src/app.js \
    && npm run build

FROM nginx:alpine
COPY --from=build /app/public/ /usr/share/nginx/html/
