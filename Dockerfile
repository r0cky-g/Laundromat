# syntax=docker/dockerfile:1
FROM postgres:16 AS postgres
COPY --chmod=0755 deploy/init-postgres.sh /docker-entrypoint-initdb.d/10-laundromat.sh

FROM mysql:8.4 AS mysql
COPY deploy/init-mysql.sql /docker-entrypoint-initdb.d/10-laundromat.sql

FROM nginx:alpine AS frontend
COPY frontend/ /usr/share/nginx/html/
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
RUN printf '%s\n' "window.LAUNDRY_API_BASE_URL = '';" > /usr/share/nginx/html/assets/js/api-config.js

# Build all service JARs in one Maven run.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY account-service/ account-service/
COPY advancefeature-service/ advancefeature-service/
COPY api-gateway/ api-gateway/
COPY machine-service/ machine-service/
COPY notification-service/ notification-service/
COPY payment-service/ payment-service/
COPY reservation-service/ reservation-service/
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -ntp package -Dmaven.test.skip=true \
    && mkdir /jars \
    && for target in */target; do \
         service="$(dirname "$target")"; \
         cp "$target"/*.jar "/jars/$service.jar" || exit 1; \
       done

FROM eclipse-temurin:21-jre AS backend
WORKDIR /app
COPY --from=build /jars/ /app/
USER 10001
ENTRYPOINT ["java", "-jar"]
