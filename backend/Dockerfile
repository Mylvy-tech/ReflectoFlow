# ---- Build stage: compiles the app into one jar ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
# gradlew must use Linux line endings, and a Windows checkout can break that
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew --no-daemon bootJar -x test \
    && cp "$(ls build/libs/*.jar | grep -v -- '-plain.jar' | head -n1)" app.jar

# ---- CI runtime stage: uses the JAR built with the runner's Gradle cache ----
FROM eclipse-temurin:21-jre AS ci-runtime
WORKDIR /app
COPY build/libs/*.jar /tmp/build/
RUN set -eu; \
    jar="$(find /tmp/build -maxdepth 1 -type f -name '*.jar' ! -name '*-plain.jar' -print -quit)"; \
    if [ -z "$jar" ]; then echo "No executable JAR found in build/libs" >&2; exit 1; fi; \
    cp "$jar" app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

# ---- Run stage: only Java and the jar ----
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /app/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]