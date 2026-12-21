# Frontend Angular : compilation, puis serveur Node qui sert l'application.
# Le serveur compilé contient ses dépendances : l'image finale n'a pas de node_modules.
FROM node:24-bookworm-slim AS construction
WORKDIR /construction
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build

FROM node:24-bookworm-slim
WORKDIR /application
COPY --from=construction /construction/dist/frontend ./dist/frontend
USER node
ENV NODE_ENV=production \
    PORT=4200 \
    NG_ALLOWED_HOSTS=localhost,127.0.0.1
EXPOSE 4200
CMD ["node", "dist/frontend/server/server.mjs"]
