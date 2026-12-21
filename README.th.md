<div align="center">
<img src="app/src/main/res/drawable/nux_icon.png" alt="โลโก้ Ellen Joe Launcher" width="112" height="112">

# Ellen Joe Launcher

Launcher สำหรับ **Minecraft: Java Edition** บน Android ด้วยหน้าตาแก้วมืดที่ได้แรงบันดาลใจจาก Ellen Joe (*Zenless Zone Zero*)

[![ดาวน์โหลด](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/ใบอนุญาต-GPL--3.0-blue.svg)](LICENSE)

</div>

> **เวอร์ชันปรับแต่งที่ไม่เป็นทางการ** ไม่ได้เชื่อมโยงกับ Mojang Studios, Microsoft หรือ HoYoverse

## ภาพรวม

สร้างต่อจาก AmberLauncher, NUX Launcher, Zalith Launcher 2 และ PojavLauncher มี Java 8/17/21/25 และ renderer สำหรับมือถือ รองรับ instance แยกกัน และติดตั้ง mod, shader, resource pack และ modpack จาก Modrinth/CurseForge

## คุณสมบัติที่มีจริง

- **Instance แยกอิสระ** แต่ละอันมีเวอร์ชัน Minecraft, loader, mod และการตั้งค่าของตัวเอง
- **Modpack ได้ instance ใหม่เสมอ**: อ่านชื่อ, เวอร์ชัน Minecraft, loader, เวอร์ชัน loader และรายการ mod จาก `.mrpack`/`.zip` ไม่เขียนทับ instance ที่เลือกอยู่ ดาวน์โหลดแบบขนานจำกัดจำนวน มี retry แบบ backoff, ตรวจ hash และไฟล์ `.part` หากไฟล์ใดล้มเหลวจะแจ้ง ไม่ปลอมแปลงว่าเสร็จ
- **Vanilla, Fabric (รวม Legacy Fabric), Forge, NeoForge และ Quilt**
- **หน้า Mod**: ค้นหา Modrinth/CurseForge, จัดการ dependency, นำเข้าไฟล์ในเครื่อง พร้อมหน้าต่างความคืบหน้าและปุ่มยกเลิก
- **พื้นหลังปรับได้**: รูปภาพ, GIF/MP4 พร้อม poster สำรอง, ปุ่มเปิด/ปิด, เสียง และหยุดอัตโนมัติเมื่อแอปอยู่เบื้องหลังหรือเปิดโหมดประหยัดพลังงาน
- **ควบคุมสัมผัส** ปรับแต่งได้, macro, gyro, gamepad และคีย์บอร์ดจริง
- **ประสิทธิภาพ**: โปรไฟล์แบตเตอรี่/สมดุล/ประสิทธิภาพ, วิเคราะห์ crash และอัดหน้าจอ
- **ภาษา**: เวียดนาม (ค่าเริ่มต้น), อังกฤษ, สเปน, ฟิลิปปินส์, โปรตุเกส, ไทย, จีนตัวย่อ และอินโดนีเซีย

## ภาพหน้าจอ

![หน้าแรก](docs/screenshots/home-v2.jpg)
![Mod](docs/screenshots/mods.jpg)
![เกี่ยวกับ](docs/screenshots/about.jpg)

## ดาวน์โหลดและติดตั้ง

1. เปิด [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
2. ดาวน์โหลด `EllenJoeLauncher-release.apk` (แนะนำ) หรือ `EllenJoeLauncher-debug.apk`
3. ติดตั้งบน Android 8.0+ (API 26), `arm64-v8a` แนะนำ RAM 4 GB และพื้นที่ว่างหลาย GB
4. อัปเดตได้ในแอป (**ตั้งค่า → อัปเดต**) โดยใช้ลายเซ็นเดิม

## ความต้องการและการ build

มือถือ: Android 8.0+, arm64-v8a, RAM 4 GB, พื้นที่ว่าง 3–5 GB
เครื่อง build: JDK 17+, Android SDK Platform 37 + Build Tools 36+ และอินเทอร์เน็ตครั้งแรก

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# สร้าง local.properties (อย่า commit) โดยระบุ: sdk.dir=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

GitHub Actions จะ build APK และแนบเป็น artifact ให้ทุกครั้ง

## การใช้งาน

1. เพิ่มบัญชี (**Microsoft**, **Ely.by** หรือออฟไลน์) ในแท็บบัญชี
2. ที่หน้าแรก สร้าง instance หรือใช้ขั้นตอน modpack จาก `.mrpack`/`.zip`
3. กด **ดาวน์โหลด** รอให้เสร็จ แล้วกด **เล่น** — instance ที่ยังติดตั้งไม่เสร็จจะเล่นไม่ได้
4. ติดตั้ง mod ในแท็บ Mod การติดตั้ง modpack ที่นี่ก็จะสร้าง instance ใหม่เช่นกัน
5. ปรับพื้นหลัง, ชุดสี, การควบคุม และประสิทธิภาพในตั้งค่า

## รายงานปัญหา

เปิด issue พร้อมรุ่นมือถือ, เวอร์ชัน Android, เวอร์ชัน launcher, instance/loader/Minecraft และ log จากตัววิเคราะห์ crash (ไม่ควรใส่ token หรือคีย์)

## ภาษา

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## กิตติกรรมประกาศและใบอนุญาต

สร้างต่อจาก [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher), [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs), [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2), [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) และ [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) ดูรายละเอียดใน [NOTICE.md](NOTICE.md) ใบอนุญาต [GNU GPL v3.0](LICENSE)
