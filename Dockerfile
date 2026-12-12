FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app

RUN apk add --no-cache curl \
    && mkdir -p lib out \
    && curl -fSL "https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar" \
       -o lib/mysql-connector-j-8.4.0.jar

COPY src ./src
RUN javac -d out $(find src -name "*.java")

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=build /app/out ./out
COPY --from=build /app/lib ./lib
COPY web ./web
COPY sql ./sql

RUN chown -R appuser:appgroup /app
USER appuser

EXPOSE 8080
CMD ["java", "-cp", "out:lib/*", "com.sms.web.StudentWebServer"]
