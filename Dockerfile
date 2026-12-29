# ---------- Stage 1: build the application with Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Copy only pom.xml first: Docker caches the downloaded dependencies until pom.xml changes
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# ---------- Stage 2: small runtime image (only Java, no Maven, no source code) ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
# Run as a normal user instead of root (safer)
RUN useradd --system --create-home spendwise
COPY --from=build /app/target/*.jar app.jar
USER spendwise
EXPOSE 8080
# MaxRAMPercentage keeps Java inside the memory limit of small free hosts
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
