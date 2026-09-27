FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY pom.xml ./
COPY src ./src
RUN mvn --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN addgroup --system recruitai \
    && adduser --system --ingroup recruitai recruitai \
    && mkdir -p /var/lib/recruitai/cvs \
    && chown -R recruitai:recruitai /var/lib/recruitai
WORKDIR /app
COPY --from=build --chown=recruitai:recruitai /workspace/target/recruitai-backend-*.jar app.jar

USER recruitai
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
