# Step 1: Use Eclipse Temurin (Industry Standard) instead of deprecated OpenJDK
FROM eclipse-temurin:17-jdk-focal

# Step 2: Set the working directory
WORKDIR /app

# Step 3: Copy the JAR (Ensure you ran 'mvn clean package' first)
COPY target/*.jar app.jar

# Step 4: Run the app
ENTRYPOINT ["java", "-jar", "app.jar"]