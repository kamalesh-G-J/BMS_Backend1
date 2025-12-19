FROM eclipse-temurin:17-jdk-alpine

WORKDIR /app

# Copy the Java source file
COPY SimpleAPI.java .

# Compile the Java application
RUN javac SimpleAPI.java

# Expose the port (Render will set this dynamically via PORT environment variable)
EXPOSE 8080

# Run the application
CMD ["java", "SimpleAPI"]

