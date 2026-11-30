# One Dockerfile for every service:  docker build --build-arg MODULE=auth-service -t tradenest-auth .
# MODULE is one of: auth-service | market-service | trading-service | analytics-service | api-gateway
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml .
COPY common ./common
COPY auth-service ./auth-service
COPY market-service ./market-service
COPY trading-service ./trading-service
COPY analytics-service ./analytics-service
COPY api-gateway ./api-gateway
RUN mvn -B -q -DskipTests -pl ${MODULE} -am package

FROM eclipse-temurin:21-jre
ARG MODULE
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 1001 --create-home app
WORKDIR /app
COPY --from=build /src/${MODULE}/target/${MODULE}-*.jar /app/app.jar
RUN mkdir -p /app/data && chown -R app:app /app
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
