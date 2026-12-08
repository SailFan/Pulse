# 真实 Gatling Injector 镜像
# 构建：docker build -t pulse-injector .   （在 injector/ 目录）
FROM maven:3.9-eclipse-temurin-17

WORKDIR /app

# 1) 预下载 injector 自身依赖
COPY pom.xml .
RUN mvn -q -B dependency:go-offline || true

# 2) 预下载 Gatling 依赖与插件（gatling-template），运行时临时工程直接复用 ~/.m2 缓存，避免每次压测重新下载
COPY src/main/resources/gatling-template/pom.xml /tmp/gatling-template/pom.xml
RUN cd /tmp/gatling-template \
    && mvn -q -B dependency:go-offline || true \
    && mvn -q -B dependency:resolve-plugins || true

# 3) 打包 injector 应用
COPY src ./src
RUN mvn -q -B -DskipTests package

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "target/pulse-injector-0.1.0.jar"]
