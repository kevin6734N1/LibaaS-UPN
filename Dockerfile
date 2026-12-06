# syntax=docker/dockerfile:1
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /build
# Limite de memoria del builder: obligatorio en EC2 t3 (1 GiB de RAM) para que
# mvn dependency:go-offline no agote la instancia durante el build.
ENV MAVEN_OPTS="-Xmx512m -XX:MaxMetaspaceSize=256m"

# Copiar definicion de build y wrappers
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw mvnw.cmd ./

# Descargar dependencias
RUN mvn dependency:go-offline -B || true

# Copiar fuentes y recursos web
COPY src ./src
COPY WebContent ./WebContent

# Compilar y generar artefacto WAR
RUN mvn clean package -DskipTests

# Runtime final con Apache Tomcat 11 y JDK 21
FROM tomcat:11.0-jdk21
LABEL maintainer="LibaaS Team"
LABEL description="Contenedor de aplicacion LibaaS sobre Tomcat 11 y JDK 21"

# Eliminar aplicaciones predeterminadas para arranque limpio
RUN rm -rf /usr/local/tomcat/webapps/*

# Copiar la aplicacion LibaaS generada
COPY --from=builder /build/target/LibaaS.war /usr/local/tomcat/webapps/LibaaS.war

# Configuracion de entorno por defecto
ENV DB_HOST=db \
    DB_PORT=3306 \
    DB_NAME=libaas_upn \
    DB_USER=libaas_app \
    DB_PASSWORD="" \
    CATALINA_OPTS="-Dfile.encoding=UTF-8 -Duser.timezone=America/Lima"

EXPOSE 8080

# Comprobacion de salud (valida que la app responde y conecta a BD)
HEALTHCHECK --interval=10s --timeout=5s --start-period=20s --retries=5 \
  CMD curl -f http://localhost:8080/LibaaS/health || exit 1

CMD ["catalina.sh", "run"]
