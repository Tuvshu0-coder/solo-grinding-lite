# Render builds this image. WebLauncher reads src/main/webapp and target/classes from disk, so the
# whole project folder stays in the image (fine at ~1 MB of source).
FROM maven:3.9-eclipse-temurin-21
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY . .
RUN mvn -q -B compile dependency:copy-dependencies -DincludeScope=runtime
# -Xmx keeps Java inside Render's free 512 MB
CMD ["java", "-Xmx300m", "-cp", "target/classes:target/dependency/*", "server.WebLauncher"]
