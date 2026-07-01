# 演示站防护

用于限制演示角色在 Halo 控制台执行高风险操作的插件。

## 当前能力

- 通过插件设置维护演示角色标识、保护路径和放行路径。
- 默认拦截演示角色对受保护路径发起的 `POST`、`PUT`、`PATCH`、`DELETE` 请求。
- 默认关闭防护，避免安装后误伤管理员。
- Console 页面已注册到工具菜单。

## 开发约定

新建 Halo 插件必须优先使用官方脚手架：

```bash
pnpm create halo-plugin
```

不要复制已有插件目录改名初始化，容易带入脏配置、缓存和错误依赖。

## 开发环境

- Java 21+
- Node.js 18+
- pnpm

## 开发

```bash
./gradlew haloServer
```

```bash
cd ui
pnpm install
pnpm dev
```

## 构建

```bash
./gradlew build
```

构建完成后，可以在 `build/libs` 目录找到插件 jar 文件。

## 许可证

[GPL-3.0](./LICENSE) © Lywq
