FROM mcr.microsoft.com/playwright:v1.49.0-noble
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev
COPY server.js .
ENV RUNNER_MODE=playwright \
    HEADLESS=true \
    PORT=9090 \
    CORS_ORIGINS=http://localhost,http://127.0.0.1
EXPOSE 9090
CMD ["node", "server.js"]
