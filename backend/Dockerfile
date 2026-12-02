# ===== Giai doan 1: build bang Maven =====
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy rieng pom.xml truoc de tan dung cache cua Docker cho buoc tai dependency.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B package -DskipTests

# ===== Giai doan 2: chi giu JRE + jar =====
FROM eclipse-temurin:21-jre
WORKDIR /app

# Render tu cap bien PORT khi chay. Gia tri 8080 o day chi la mac dinh cho
# truong hop chay Docker thu cong; khi Render chay, bien PORT cua Render thang.
# Khong duoc hardcode mot cong khac trong ENTRYPOINT.
ENV PORT=8080

# Gioi han heap theo RAM cua container thay vi theo RAM cua ca may host.
# Goi mien phi cua Render chi co 512MB; JVM mac dinh co the lay 1/4 RAM host va
# bi he thong giet giua luc khoi dong.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC"

COPY --from=build /app/target/dryfood-1.0.0.jar app.jar

# EXPOSE chi la tai lieu, khong phai co che bind. Cong that su duoc quyet dinh
# boi server.port=${PORT} trong application.properties.
EXPOSE 8080

# Dung dang shell de JAVA_OPTS duoc mo rong, va exec de java la PID 1 (nhan
# duoc tin hieu dung container tu Render thay vi bi treo cho het timeout).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
