# Windows 打包说明

这个目录用于把项目打成一个可安装的 Windows 程序。

## 产物结构

安装包内包含:

- `qq-robot-launcher.jar`: 桌面启动器，负责配置界面和一键启动。
- `backend/qq-robot-1.0.0.jar`: 现有 Spring Boot 后端。

如果项目根目录存在 `NapCat.Shell.Windows.OneKey.zip`，打包脚本会把它一起放进安装程序。用户安装后首次点击“一键启动”时，启动器会自动解压到:

```text
%APPDATA%\QQRobot\napcat
```

也可以手动在界面里选择已有的 NapCat Shell 目录，例如:

```text
C:\napcat\NapCat.Shell.Windows.OneKey\NapCat.44498.Shell
```

启动器会校验这个目录下的 `QQ.exe`，并继续查找 `versions\<版本号>\resources\app\napcat`。

## 打包命令

先确保 `target\qq-robot-1.0.0.jar` 已存在，然后执行:

```powershell
.\packaging\package-windows.ps1
```

生成 `exe` 或 `msi` 安装包时，Windows 上还需要:

- JDK 14+ 的 `jpackage.exe`，建议使用 JDK 21。
- WiX Toolset 3.x，且 `candle.exe`、`light.exe` 能在 PATH 中找到。

如果机器上已经安装了 JDK 21，但 PATH 还是 Java 8，可以临时指定:

```powershell
$env:JAVA_HOME="C:\Users\Administrator\.jdks\ms-21.0.11"
```

这个脚本不会执行 Maven，也不会下载依赖。它只会:

1. 用 `javac` 编译启动器。
2. 复制现有后端 jar。
3. 调用 JDK 自带的 `jpackage` 生成安装包。

输出位置:

```text
dist\installer
```

如果暂时没有安装 WiX，可以先生成可运行目录:

```powershell
.\packaging\package-windows.ps1 -PackageType app-image
```

`app-image` 不是安装包，但可以先验证启动器和后端是否被正确打进去。

## 用户配置保存位置

启动器会把用户配置保存到:

```text
%APPDATA%\QQRobot\config
```

后端运行日志和 NapCat 启动日志保存到:

```text
%APPDATA%\QQRobot\logs
```

后端启动时会读取启动器生成的外部配置，因此用户无需手动修改 jar 内的 `application.yml` 或 `mybot.bot.json`。
