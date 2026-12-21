# 1) Build the React frontend (output goes to /app/src/main/resources/static)
FROM node:20 AS web
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm install
COPY frontend/ ./
RUN npm run build

# 2) Build the Java app with the React build inside it
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN rm -rf src/main/resources/static
COPY --from=web /app/src/main/resources/static ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# 3) Run
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/clinic-queue-0.1.0.jar app.jar
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
