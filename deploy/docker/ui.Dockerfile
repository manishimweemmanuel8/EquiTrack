# Build the Angular UI and serve it with nginx.
#   docker build -f deploy/docker/ui.Dockerfile -t equitrack/asset-management-ui:dev .
FROM node:26-alpine AS build
WORKDIR /workspace
COPY asset-management-ui/package*.json ./
RUN npm ci --legacy-peer-deps
COPY asset-management-ui/ ./
RUN npm run build -- --configuration=production

FROM nginx:alpine
RUN rm -rf /usr/share/nginx/html/*
# Angular outputs to dist/<project-name>/browser by default in Angular 17+
COPY --from=build /workspace/dist/asset-management-ui/browser/ /usr/share/nginx/html/
COPY deploy/docker/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
