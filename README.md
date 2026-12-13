# ACE Detect

ACE 风格的 Android 环境检测工具。只读检测，不修改系统。

## 下载

直接下载 [ACEDetect.apk](ACEDetect.apk) 安装。

## 检测项

九项检测，对齐腾讯 ACE 客户端环境探测逻辑：

| # | 检测项 | 检测内容 |
|---|---|---|
| 1 | Root 探测链 | 8 个槽位 OR 聚合（su 路径、Magisk、KSU 目录） |
| 2 | Bootloader / Verified Boot | `verifiedbootstate`、`flash.locked`、`vbmeta.device_state` |
| 3 | SELinux 状态 | `/proc/self/attr/current` 上下文、policyvers、enforce |
| 4 | 开发者选项 / ADB | `ro.debuggable`、`ro.build.type`、adb_enabled |
| 5 | 系统属性一致性 | `ro.build.tags`、`ro.secure`、fingerprint |
| 6 | 厂商属性 / 分区 | veritymode、warranty_bit、overlay 挂载数 |
| 7 | 虚拟管道 / 模拟器 | qemu/goldfish 管道、hardware 字段 |
| 8 | 风险包名 / 框架 | Xposed、LSPosed、Magisk、KSU、多开框架 |
| 9 | Keystore / 设备身份 | AndroidKeyStore API 实际生成密钥验证 |

## 判定规则

每项输出 **通过** 或 **风险**，并在详情里列出实际读到的值。

## 设计原则

- **只读**：不写系统分区，不改任何设置
- **无网络**：不联网，不采集数据
- **无广告**：纯本地检测
- **开源**：源码全在仓库里

## 为什么做这个

腾讯 ACE 的检测逻辑不公开，但它的探测点可以从公开资料反推出来。这个工具把那些探测点做成了一个可以自己跑的体检工具，用来：

- 检查手机环境是否会被游戏反作弊判定为异常
- root 前后对比环境变化
- 排查某个 App 为什么拒绝运行

## 构建

```sh
javac -source 8 -target 8 \
  -bootclasspath $ANDROID_HOME/platforms/android-34/android.jar \
  -d build/classes app/src/main/java/com/dafayu/acedetect/MainActivity.java

dalvik-exchange --dex --output=build/classes.dex build/classes

aapt package -f -M app/src/main/AndroidManifest.xml \
  -S app/src/main/res \
  -I $ANDROID_HOME/platforms/android-34/android.jar \
  -F build/app.apk

# 加入 classes.dex（resources.arsc 必须不压缩）
cd build && mkdir apk && cd apk
unzip -o ../app.apk
cp ../classes.dex .
zip -0 -r ../app-final.apk resources.arsc
zip -r ../app-final.apk AndroidManifest.xml classes.dex res

# 对齐 + 签名
zipalign -f -p 4 ../app-final.apk ../app-aligned.apk
apksigner sign --ks mykey.jks --out ACEDetect.apk ../app-aligned.apk
```

## 注意

- `resources.arsc` 必须用 `zip -0`（不压缩）打包，否则 Android 11+ 会拒绝安装
- 需要 minSdk 21+，targetSdk 34

## 许可

MIT
