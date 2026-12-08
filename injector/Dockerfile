# 真实 Gatling Injector 镜像
# 阶段二启用：执行上传的 Simulation 脚本，回传指标与原生报告。
# 构建：docker build -t pulse-injector .
FROM maven:3.9-eclipse-temurin-17

WORKDIR /app

# 先拷贝 pom 并拉依赖（利用 Docker 层缓存加速后续构建）
COPY pom.xml .
RUN mvn -q dependency:go-offline

COPY src ./src

# 打包 injector 应用
RUN mvn -q -DskipTests package

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "target/pulse-injector-0.1.0.jar"]
