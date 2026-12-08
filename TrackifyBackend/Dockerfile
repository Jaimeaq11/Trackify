# --- Fase 1: compilar el jar con Maven ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Primero solo el pom para cachear las dependencias entre despliegues
COPY pom.xml .
RUN mvn -q dependency:go-offline

COPY src ./src
RUN mvn -q package -DskipTests

# --- Fase 2: imagen ligera solo con el JRE ---
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

# Carpeta para las fotos de perfil (en Render se borra en cada despliegue)
RUN mkdir -p uploads

EXPOSE 8080

# Limitamos la RAM para que entre en los 512 MB del plan gratis de Render
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+UseSerialGC", "-jar", "app.jar"]
