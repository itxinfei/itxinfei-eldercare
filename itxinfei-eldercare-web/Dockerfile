# itxinfei-eldercare-web 后端镜像（JDK 25 运行时；pom finalName=itxinfei-eldercare-web，产物 target/itxinfei-eldercare-web.jar）
# 用法：docker build -t itxinfei-eldercare-web -f Dockerfile .
# 无 application-prod.yml，故不追加 --spring.profiles.active=prod（行为与 application.yml 一致）
# JDK 25 LTS 运行时；手册 §8 统一口径 eclipse-temurin:25-jre（实测解析为 25.0.5.1，
# 高于手册 §2 定版 25.0.3，属补丁前进；镜像站无 25.0.3 补丁 tag）
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY target/itxinfei-eldercare-web.jar app.jar
EXPOSE 9995
# 修改点：与本地联调启动参数对齐。Orika 1.5.4 的 CloneableConverter 在 JDK 17+ 反射调用
# Object.clone() 会触发 InaccessibleObjectException（module java.base does not "opens java.lang"），
# 导致 BeanConv 静态初始化失败、登录接口 500。必须开放该包。
ENTRYPOINT ["java", "--add-opens", "java.base/java.lang=ALL-UNNAMED", "-jar", "app.jar"]
