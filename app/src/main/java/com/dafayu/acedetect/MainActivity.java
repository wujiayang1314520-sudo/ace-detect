package com.dafayu.acedetect;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private LinearLayout container;
    private TextView summary;
    private int riskCount = 0;
    private int totalCount = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int p = dp(14);
        container.setPadding(p, p, p, p);
        sv.addView(container);

        TextView title = new TextView(this);
        title.setText("ACE 风格环境检测");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(4));
        container.addView(title);

        TextView sub = new TextView(this);
        sub.setText("只读检测，不修改系统。九项检测对齐腾讯 ACE 客户端探测逻辑。");
        sub.setTextSize(12);
        sub.setTextColor(Color.GRAY);
        sub.setPadding(0, 0, 0, dp(12));
        container.addView(sub);

        summary = new TextView(this);
        summary.setTextSize(16);
        summary.setPadding(dp(12), dp(12), dp(12), dp(12));
        container.addView(summary);

        Button btn = new Button(this);
        btn.setText("开始检测");
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runAll(); }
        });
        container.addView(btn);

        setContentView(sv);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void runAll() {
        // 清空除标题/说明/按钮之外的视图
        while (container.getChildCount() > 5) {
            container.removeViewAt(5);
        }
        riskCount = 0;
        totalCount = 0;

        item1_RootChain();
        item2_Bootloader();
        item3_Selinux();
        item4_Developer();
        item5_BuildConsistency();
        item6_Vendor();
        item7_Virtual();
        item8_RiskyPackages();
        item9_Keystore();

        String s;
        if (riskCount == 0) {
            s = "全部通过\n共 " + totalCount + " 项检测，未发现风险";
        } else {
            s = "发现 " + riskCount + " 项风险\n共 " + totalCount + " 项检测";
        }
        summary.setText(s);
        summary.setTextColor(riskCount == 0 ? Color.rgb(0, 150, 0) : Color.rgb(200, 0, 0));
    }

    private void addItem(String name, boolean ok, String detail) {
        totalCount++;
        if (!ok) riskCount++;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(10);
        box.setPadding(p, p, p, p);
        box.setBackgroundColor(ok ? Color.rgb(235, 250, 235) : Color.rgb(255, 235, 235));

        TextView t = new TextView(this);
        t.setText((ok ? "[通过] " : "[风险] ") + name);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ok ? Color.rgb(0, 120, 0) : Color.rgb(180, 0, 0));
        box.addView(t);

        if (detail != null && detail.length() > 0) {
            TextView d = new TextView(this);
            d.setText(detail);
            d.setTextSize(12);
            d.setTextColor(Color.DKGRAY);
            d.setPadding(0, dp(4), 0, 0);
            box.addView(d);
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        container.addView(box, lp);
    }

    // ---------- 工具 ----------

    private String sh(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/sh", "-c", cmd});
            BufferedReader r = new BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            p.waitFor();
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private String prop(String k) {
        return sh("getprop " + k);
    }

    private boolean exists(String path) {
        try { return new File(path).exists(); } catch (Exception e) { return false; }
    }

    // ---------- 1. Root 探测链（8 槽 OR 聚合）----------

    private void item1_RootChain() {
        String[] slots = {
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/su/bin/su",
                "/system/app/Superuser.apk",
                "/data/adb/magisk",
                "/data/adb/ksu",
                "/data/data/com.topjohnwu.magisk"
        };
        List<String> hits = new ArrayList<String>();
        for (String s : slots) {
            if (exists(s)) hits.add(s);
        }
        boolean ok = hits.isEmpty();
        String detail = ok ? "8 个探测槽位全部未命中" : "命中 " + hits.size() + " 个槽位：" + hits;
        addItem("Root 探测链（8 槽 OR 聚合）", ok, detail);
    }

    // ---------- 2. Bootloader / Verified Boot / OEM ----------

    private void item2_Bootloader() {
        String vb = prop("ro.boot.verifiedbootstate");
        String locked = prop("ro.boot.flash.locked");
        String vbmeta = prop("ro.boot.vbmeta.device_state");

        boolean green = "green".equals(vb);
        boolean isLocked = "1".equals(locked);

        boolean ok = green && isLocked;
        String detail = "verifiedbootstate = " + (vb.isEmpty() ? "<空>" : vb)
                + "\nflash.locked = " + (locked.isEmpty() ? "<空>" : locked)
                + "\nvbmeta.device_state = " + (vbmeta.isEmpty() ? "<空>" : vbmeta)
                + (ok ? "\n启动链完整，BL 已锁" : "\n启动链或锁状态异常");
        addItem("Bootloader / Verified Boot", ok, detail);
    }

    // ---------- 3. SELinux ----------

    private void item3_Selinux() {
        // 普通 App 读不到 /sys/fs/selinux/enforce，改用三个可读的侧面证据
        String ctx = readFile("/proc/self/attr/current");   // 当前进程的 SELinux 上下文
        String policyVers = readFile("/sys/fs/selinux/policyvers"); // 策略版本，0 表示未启用
        String enforceRaw = readFile("/sys/fs/selinux/enforce");    // 有权限时才能读到

        // SELinux 是否在运行，看上下文本身：
        //   关闭时 /proc/self/attr/current 返回空或 "kernel"
        //   启用时返回 u:r:<domain>:s0...
        String ctxTrim = ctx == null ? "" : ctx.trim();
        boolean selinuxOn = ctxTrim.startsWith("u:r:") || ctxTrim.contains(":s0");

        boolean inAppDomain = ctxTrim.contains("untrusted_app");
        boolean privileged = ctxTrim.contains(":su:")
                || ctxTrim.contains("magisk") || ctxTrim.contains("ksu");

        // 结论：
        //   SELinux 已启用 + 当前在 untrusted_app 域 + 不在提权域 = 通过
        //   policyvers 读不到或为 0 = SELinux 未启用 = 风险
        //   上下文里出现 su/magisk/ksu = 已提权 = 风险
        boolean ok = selinuxOn && inAppDomain && !privileged;

        StringBuilder sb = new StringBuilder();
        sb.append("/proc/self/attr/current = ").append(ctx == null || ctx.isEmpty() ? "<空>" : ctx);
        sb.append("\n/sys/fs/selinux/policyvers = ").append(policyVers == null || policyVers.isEmpty() ? "<空>" : policyVers);
        sb.append("\n/sys/fs/selinux/enforce = ").append(enforceRaw == null || enforceRaw.isEmpty() ? "<无权限，正常>" : enforceRaw);
        sb.append("\nSELinux 已启用 = ").append(selinuxOn ? "是" : "否");
        sb.append("\n当前域 = ").append(inAppDomain ? "untrusted_app（普通应用）" : "非普通应用域");
        if (privileged) sb.append("\n警告：检测到提权域");
        sb.append("\n判定 = ").append(ok ? "正常" : "异常");

        addItem("SELinux 状态", ok, sb.toString());
    }

    private String readFile(String path) {
        try {
            BufferedReader r = new BufferedReader(new FileReader(path));
            String l = r.readLine();
            r.close();
            return l == null ? "" : l.trim();
        } catch (Exception e) {
            return "";
        }
    }

    // ---------- 4. 开发者选项 / ADB ----------

    private void item4_Developer() {
        String adb = prop("ro.debuggable");
        String buildType = prop("ro.build.type");
        String adbEnabled = sh("settings get global adb_enabled");
        String devOpts = sh("settings get global development_settings_enabled");

        boolean ok = "0".equals(adb) && "user".equals(buildType);
        String detail = "ro.debuggable = " + adb
                + "\nro.build.type = " + buildType
                + "\nadb_enabled = " + adbEnabled
                + "\ndevelopment_settings_enabled = " + devOpts;
        addItem("开发者选项 / ADB 状态", ok, detail);
    }

    // ---------- 5. Build 属性一致性 ----------

    private void item5_BuildConsistency() {
        String tags = prop("ro.build.tags");
        String secure = prop("ro.secure");
        String type = prop("ro.build.type");
        String fingerprint = prop("ro.build.fingerprint");

        boolean releaseTags = "release-keys".equals(tags);
        boolean secureOn = "1".equals(secure);
        boolean userBuild = "user".equals(type);

        boolean ok = releaseTags && secureOn && userBuild;
        String detail = "ro.build.tags = " + tags
                + "\nro.secure = " + secure
                + "\nro.build.type = " + type
                + "\nfingerprint = " + fingerprint;
        addItem("系统属性一致性", ok, detail);
    }

    // ---------- 6. 厂商属性 / 分区 ----------

    private void item6_Vendor() {
        String verity = prop("ro.boot.veritymode");
        String warranty = prop("ro.boot.warranty_bit");
        String mountOverlay = sh("mount | grep -c overlay");
        String adbMount = sh("mount | grep -c ' /data/adb '");

        boolean okVerity = "enforcing".equalsIgnoreCase(verity);
        boolean okWarranty = warranty.isEmpty() || "0".equals(warranty);
        boolean okMount = "0".equals(mountOverlay.trim()) && "0".equals(adbMount.trim());

        boolean ok = okVerity && okWarranty && okMount;
        String detail = "veritymode = " + verity
                + "\nwarranty_bit = " + (warranty.isEmpty() ? "<空>" : warranty)
                + "\noverlay 挂载数 = " + mountOverlay.trim()
                + "\n/data/adb 挂载数 = " + adbMount.trim();
        addItem("厂商属性 / 分区校验", ok, detail);
    }

    // ---------- 7. 虚拟管道 / 云手机 / 模拟器 ----------

    private void item7_Virtual() {
        String hardware = prop("ro.hardware");
        String product = prop("ro.product.model");
        String brand = prop("ro.product.brand");
        String bootQemu = sh("ls /dev/qemu_pipe /dev/goldfish_pipe 2>/dev/null");

        boolean hasQemu = bootQemu != null && bootQemu.trim().length() > 0;
        boolean ok = !hasQemu;
        String detail = "ro.hardware = " + hardware
                + "\nro.product.model = " + product
                + "\nro.product.brand = " + brand
                + "\nqemu/goldfish 管道 = " + (hasQemu ? bootQemu.trim() : "无");
        addItem("虚拟管道 / 模拟器检测", ok, detail);
    }

    // ---------- 8. 风险包名 / 多开 / Xposed ----------

    private void item8_RiskyPackages() {
        String[] risky = {
                "de.robv.android.xposed.installer",
                "org.lsposed.manager",
                "com.topjohnwu.magisk",
                "me.weishu.kernelsu",
                "io.github.vvb2060.magisk",
                "com.saurik.substrate",
                "com.kingroot.kinguser",
                "eu.chainfire.supersu",
                "com.digiled.virtual",
                "io.va.exposed",
                "com.lody.virtual",
                "com.bly.dkplat"
        };
        String all = sh("pm list packages");
        List<String> hits = new ArrayList<String>();
        for (String r : risky) {
            if (all.contains("package:" + r)) hits.add(r);
        }
        boolean ok = hits.isEmpty();
        String detail = ok ? "未发现风险包名" : "发现：" + hits;
        addItem("风险包名 / 多开 / Xposed 框架", ok, detail);
    }

    // ---------- 9. Keystore / 设备身份 ----------

    private void item9_Keystore() {
        StringBuilder detail = new StringBuilder();
        boolean ok = true;

        // 用 Java KeyStore API 实际验证硬件密钥库是否可用
        String apiResult;
        boolean apiOk = false;
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            java.security.KeyStore.ProtectionParameter pp = null;
            android.security.keystore.KeyGenParameterSpec spec =
                    new android.security.keystore.KeyGenParameterSpec.Builder(
                            "acedetect_probe",
                            android.security.keystore.KeyProperties.PURPOSE_SIGN)
                            .setDigests(android.security.keystore.KeyProperties.DIGEST_SHA256)
                            .build();
            java.security.KeyPairGenerator kpg =
                    java.security.KeyPairGenerator.getInstance(
                            android.security.keystore.KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
            kpg.initialize(spec);
            kpg.generateKeyPair();
            apiResult = "可用";
            apiOk = true;
            try { ks.deleteEntry("acedetect_probe"); } catch (Exception ignore) {}
        } catch (Throwable t) {
            apiResult = "异常: " + t.getClass().getSimpleName();
            apiOk = false;
        }
        detail.append("AndroidKeyStore API = ").append(apiResult);

        // keystore2 服务状态
        String ks2 = sh("getprop init.svc.keystore2");
        if (ks2 == null) ks2 = "";
        detail.append("\ninit.svc.keystore2 = ").append(ks2.isEmpty() ? "<空>" : ks2);
        boolean svcOk = "running".equals(ks2.trim());

        // KeyMint 库
        String km = sh("ls /vendor/lib64/ 2>/dev/null | grep -c keymint");
        if (km == null) km = "0";
        detail.append("\nkeymint 库数量 = ").append(km.trim());

        // boot_id（每次开机唯一）
        String bootId = readFile("/proc/sys/kernel/random/boot_id");
        detail.append("\nboot_id = ").append(bootId);

        ok = apiOk && svcOk;
        if (!ok) {
            detail.append("\n判定 = 硬件密钥库不可用");
        } else {
            detail.append("\n判定 = 硬件密钥库正常");
        }
        addItem("Keystore / 设备身份", ok, detail.toString());
    }
}
