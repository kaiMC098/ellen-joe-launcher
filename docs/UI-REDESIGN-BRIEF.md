# Brief: Ellen Joe Launcher — UI Redesign & Upgrade

Tài liệu tổng hợp nội dung đã làm trên nhánh `feat/shell-nav-redesign` (PR #14, draft).
Dùng để "chuyên" cho AI agent tiếp theo. Repo: `/data/user/0/ai.antigem/files/home/projects/ellen-joe-launcher`.

## 0. Bối cảnh & quy tắc

- Branch hiện tại: `feat/shell-nav-redesign` (đã push, PR #14, draft, base `main`).
- Quy tắc: chỉ làm trên feature branch off `main`; không merge vào `main` mà chưa có sự cho phép của user.
- Giữ nguyên: `applicationId`/package, signing configs (`ejConsistent`/`amberRelease`), `.github/workflows/build-apk.yml`, LICENSE/NOTICE (GPL-3.0).
- API 26+, `arm64-v8a`; không thêm dependency nặng; mọi hiệu ứng nặng/AI/streaming opt-in và tự hạ cấp theo Pin / RAM thấp.

## 1. Ràng buộc cứng (giữ nguyên)

- Không đổi logic tải/modpack; không fake API; không xóa dữ liệu người dùng.
- UI string mới chỉ dùng Indonesia (dictionaries TSV: vi/en/es/fil/pt/th/zh; Vietnamese là default).
- Text ellipsis, adaptive widths, không overlap.

## 2. Đã hoàn tất (mapping section → commit / file chính)

### 2.1 Foundation UI (Liquid Glass editorial)

- `EllenGlassTokens.kt`, `EllenGlassModifier.kt`, `EllenThemePresets.kt` (RenderEffect trên API 31+, fallback translucent + 1dp specular border trên Android 8–11, scrim, 3 preset, tự downgrade khi Pin/RAM thấp).
- Các file restyle: `NuxDesignTokens.kt`, `NuxComponents.kt`, `NuxParts.kt`, `AmberTheme.kt`, `AmberGlass.kt`, `AmberPage.kt`, `AmberParts.kt`, `DashboardScreen.kt`, các dialog (`AmberDialogs.kt`, `NuxAboutDialog.kt`, ...).
- Commits: `0650e2c`, `41c2c46`, `def5db8`, `8eccc3a`, `66802fb`, `8cafc14`.

### 2.2 shell/nav (commit `8c5c54c`, file chính: `DashboardScreen.kt`)

- Rail dọc kính 2 trang + pager `1 / 2`:
  - Trang 1: Home, Versi (instance picker), Unduh (Mods), Akun, Pengaturan.
  - Trang 2: Asisten Ellen, Bersihkan Chunk, Chunk Map (đánh dấu "Segera" vì chưa có màn hình), Launcher Mods, Website/Dukung (About).
- Top glass bar: breadcrumb route hiện tại, chuyển nhanh Liquid Glass (Tắt/Nhẹ/Đầy đủ), badge BETA/DEV, shortcut Tệp, đồng hồ `HH:mm` (chỉ cập nhật khi app RESUMED).
- Fix clipping: `maxLines = 1`, `softWrap = false`, ellipsis, safe inset/cutout padding, một trạng thái active duy nhất.

### 2.3 Home + presets (commit `d9f2ca0`, files: `DashboardScreen.kt`, `core/themes/PresetPackage.kt`, `core/themes/PresetSettings.kt`, `PresetPackageTest.kt`)

- Hero card: banner Minecraft Java, chọn wallpaper/video, slider độ mờ, video mute mặc định.
- Quick-launch card: instance hiện tại, badge `TERBARU`, nút Cài đặt / Chơi / UNDUH / Muat, sửa/ganti/ubah/folder instance.
- Khu dưới: thẻ instance (+ empty state, `+ TAMBAH`), card "Akun & Skin", 2 card preset:
  - `.ejtheme` (theme + wallpaper), `.ejconf` (Config/HUD snapshot).
- Format package: ZIP, `manifest.json` (`schema: ellenjoe.preset`, version, kind, components) + `payload/<component>.json` (components whitelist: hud, glass, renderer, java, wallpaper); validate chặt (zip-slip, giới hạn dung lượng, version check, atomic write `.tmp`+`fsync`+`rename`).

### 2.4 Downloads 01–09 (commit `cef4456`, files: `ModsScreen.kt`, `SmartModPacksDialog.kt`, `DashboardScreen.kt`, `core/mods/ModFavorites.kt`, `ModFavoritesTest.kt`)

- Tab: `01 Minecraft`, `02 Optimisasi` (SmartModPacks panel: chip kelompok, centang mod, cảnh báo konflik, mod ẩn vì version, pemasangan), `03 Mod`, `04 Shader pack`, `05 Modpack`, `06 Resource pack`, `07 Schematic` (mở ContentTools), `08 Dunia`, `09 Favorit`.
- Giữ filter nền tảng (CurseForge/Modrinth), phiên bản MC, loader (Fabric/Forge/NeoForge), lối vào khóa CurseForge.
- Favorit: `ModFavorites.kt` — format `id<TAB>type<TAB>title<TAB>subtitle<TAB>icon`, escape `\`/tab/newline, loại hợp lệ `mods, shaderpacks, modpacks, resourcepacks, worlds, datapacks`, max 200, id duplikat cập nhật, baris rusak dilewati. Test: `ModFavoritesTest` (9 tests).

### 2.5 Settings 01–09 + Wardrobe (commits `d6af84e`, `7bcd64e`, `a021836`; files: `SettingsScreen.kt`, `core/wardrobe/*`, `WardrobeStoreTest.kt`, `AccountsScreen.kt`)

- Settings: 9 sub-tab ngang `01 Antarmuka … 09 Info`; reuse toàn bộ control cũ, chỉ regroup + nhãn Indonesia.
- Wardrobe store (pure Kotlin): `core/wardrobe/WardrobeModels.kt`, `WardrobeStorage.kt`, `WardrobeStore.kt` + test `WardrobeStoreTest.kt` (15 tests). Quy tắc: header `EJWARDROBE 1`, id `[A-Za-z0-9_-]` 1–64, nama 1–40, path 1–512, model `classic|slim`, cape chỉ id cho phép, id/path unik, max 24 skin, baris rusak một dẫu bị bỏ qua.
- Wardrobe UI trong `AccountsScreen.kt`: tab Profil/Wardrobe trên kartu akun; tab Wardrobe: daftar skin đã lưu (tap để dùng, trash để xóa), "Simpan skin" (lưu skin akun đang chọn), "Impor skin" (mở dialog import hiện có), chọn cape preset với cảnh báo cape pihak ketiga chỉ qua auth/proxy tương thích; offline thì áp cape preset; persistence qua `PrefsWardrobeStorage` (SharedPreferences).

### 2.6 Upgrade phases 1–5 (branch `feat/upgrade-phase*`, PR #6–#10)

- Phase 1 audit (`442e15d`, `UPGRADE_AUDIT.md`).
- Phase 2 content (`e451b95`, `dd76c40`): schematic, YSM models, chunk cleanup an toàn (`ChunkCleanup.kt`, `SchematicLibrary.kt`, `YsmModelLibrary.kt`).
- Phase 3 multiplayer+HUD (`bbcb337`, `195399c`, `80a25c2`): room code, MultiplayerService, HUD editor với tọa độ phần trăm màn hình, element catalog, profile manager/repository.
- Phase 4 ejmod (`2023d6e`, `50df38f`, `57e2442`, `728def3`): versioned mod schema, safe archive reader, installer, persisted state, isolated runtime, launcher mods screen, `ejmod-sdk/` (manifest/theme/example).
- Phase 5 assistant (`71fb03b`, `c37f901`, `66802fb`, `74a8fdf`, `198bb42`): opt-in AI provider abstraction, encrypted key storage (`SecretStore.kt`), sanitizer, perf suggester, assistant screen trong Settings, release video decoder, GIF tắt khi background.

### 2.7 Assistant 2D Ellen Joe (branch `feat/assistant-2d-ellen`, PR #13)

- `core/assistant2d/` + `ui/assistant2d/`: models, asset registry, idle controller (IDLE/READY/THINKING/SPEAKING/ALERT; sau 15s rảnh idle ngẫu nhiên sang SLEEPY/BORED/SIPPING_DRINK/PLAYING_TAIL kèm thoại; dừng khi rời tab, app nền, ON_PAUSE, vào game), outfits (`maid_default`, `school_casual`, `shark_night`, custom pack), VFX per outfit (tự giảm/tắt ở Pin), persistence.
- Panel mounted trong About (`NuxAboutDialog.kt`, `EllenAssistantView.kt`, `AssistantPanel.kt`, `AssistantVfxLayer.kt`).
- `docs/assistant-2d.md`: bảng 36 đường dẫn asset (outfit × emotion) + lifecycle + checklist arm64.
- Tests: `AssistantKeyTest`, `AssistantSanitizerTest`, `AssistantProviderTest`, `AssistantPerfSuggesterTest`, `AssistantAssetRegistryTest`, `AssistantIdleControllerTest`, `AssistantModelsTest`, `AssistantOutfitPersistenceTest`, `AssistantPackPathTest`.

## 3. Kiểm thử

- Local (aarch64 host): `:app:compileDebugKotlin` PASS (có chạy `--rerun` để verify code mới nhất). `testDebugUnitTest`/`assembleDebug` bị chặn bởi aapt2 x86-64 (daemon không start).
- Standalone JVM harness (kotlinc + JUnitCore từ Gradle cache) — test mới của module UI:
  - `WardrobeStoreTest`: OK (15 tests)
  - `ModFavoritesTest`: OK (9 tests)
  - `PresetPackageTest`: 57 assertion (theo báo cáo trước)
- Phase pure-JVM tests (theo báo cáo): Phase1 18, Phase2 40, Phase3 26, Phase4 28, Phase5 40.
- Toàn bộ test nằm trong `app/src/test/java/com/israadev/nuxlauncher/` (kèm `assistant2d/`): AssistantKeyTest, AssistantPerfSuggesterTest, AssistantProviderTest, AssistantSanitizerTest, BackupNameTest, ChunkCleanupTest, ContentFilesTest, ContentItemHandlerTest, CurseForgeKeyTest, CurseForgeMapperTest, DownloadQueueTest, EjmodArchiveTest, EjmodManagerTest, EjmodRuntimeTest, HudCoordinatesTest, HudProfileManagerTest, HudProfileRepositoryTest, LauncherPluginHostTest, ModSuggestionTest, ModpackReaderTest, ModpackStagingTest, MultiplayerServiceTest, OnboardingGateTest, PresetPackageTest, RoomCodeTest, SchematicLibraryTest, SettingsApplyTest, SettingsDefaultsTest, SkinPoseTest, TikTokRedactionTest, VersionCompareTest, WardrobeStoreTest, YsmModelLibraryTest.
- CI (Ubuntu x86-64) chạy `testDebugUnitTest` + `assembleDebug` cho mọi PR.

## 4. Còn lại (đã biết, chưa làm)

1. Màn hình Chunk Map (ChunkBase/Viewer) — opt-in, chưa có.
2. Overlay / phát trực tiếp — opt-in, chưa có (không thêm dependency nặng).
3. CurseForge API key thật — cần secret `CURSEFORGE_API_KEY`.
4. Full lint — chặn local do aapt2.
5. Test trên thiết bị thật (arm64-v8a): xoay ngang, cutout/notch, chế độ Pin, bật/tắt Trợ lý 2D, đổi trang phục, idle 15s, wardrobe cape.
6. Merge các PR draft (user cho phép): #5, #6–#10, #11, #12, #13, #14. Cân nhắc đóng draft #5/#11/#12 nếu `feat/ui-polish-87158` supersede.
7. Các item đã biết chừa: Quilt (ẩn khỏi create-instance vì loader chưa cài), MCBBS format, icon/metadata cho modpack, modpack update/rollback, Room/DataStore migration, 3D Sofa/AI/TTS nặng.

## 5. Hướng dẫn verify (máy aarch64, aapt2 bị chặn)

```
B=/data/user/0/ai.antigem/files/home/.androidenv
export JAVA_HOME=$B/jhome
export PATH=$B/jhome/bin:/data/user/0/ai.antigem/files/home/.local/bin:$PATH
export ANDROID_HOME=/data/user/0/ai.antigem/files/home/.android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export GRADLE_USER_HOME=/data/user/0/ai.antigem/files/home/.gradle
export TMPDIR=/data/user/0/ai.antigem/files/usr/tmp
export JAVA_TOOL_OPTIONS="-Djdk.lang.Process.launchMechanism=VFORK -Djava.io.tmpdir=$TMPDIR"
G=$GRADLE_USER_HOME/wrapper/dists/gradle-9.5.0-bin/bvnork1r7n8i6kp5cnkibsc9q/gradle-9.5.0/bin/gradle
HORIZON_ENGINE=off sh $G --no-daemon -Dorg.gradle.java.home=$B/jhome -Djdk.lang.Process.launchMechanism=VFORK :app:compileDebugKotlin
```
