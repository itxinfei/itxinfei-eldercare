# xfyl-web 后端镜像（JDK 25 运行时；pom finalName=xfyl-web，产物 target/xfyl-web.jar）
# 用法：docker build -t xfyl-web -f Dockerfile .
# 无 application-prod.yml，故不追加 --spring.profiles.active=prod（行为与 application.yml 一致）
# JDK 25 LTS 运行时；手册 §8 统一口径 eclipse-temurin:25-jre（实测解析为 25.0.5.1，
# 高于手册 §2 定版 25.0.3，属补丁前进；镜像站无 25.0.3 补丁 tag）
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY target/xfyl-web.jar app.jar
EXPOSE 9995
ENTRYPOINT ["java", "-jar", "app.jar"]
