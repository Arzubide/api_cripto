# ---------- Etapa 1: compilar el .war con Maven + Java 21 ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Primero solo el pom para cachear las dependencias entre builds
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- Etapa 2: Tomcat 9 (javax.ws.rs) sobre Java 21 ----------
FROM tomcat:9.0-jdk21-temurin

# Quitar las apps de ejemplo de Tomcat
RUN rm -rf /usr/local/tomcat/webapps/*

# Driver JDBC en el classpath de Tomcat (lo necesita el pool de context.xml)
COPY --from=build /app/target/tomcat-lib/*.jar /usr/local/tomcat/lib/

# cripto.war  =>  http://localhost:8080/cripto/api/...
COPY --from=build /app/target/cripto.war /usr/local/tomcat/webapps/cripto.war

EXPOSE 8080
CMD ["catalina.sh", "run"]
