FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/classes ./classes
COPY --from=build /root/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar ./lib/gson.jar
COPY frontend ./frontend
ENV PORT=10000
EXPOSE 10000
CMD ["sh", "-c", "exec java -cp '/app/classes:/app/lib/gson.jar' com.taxifinder.ApiServer"]
