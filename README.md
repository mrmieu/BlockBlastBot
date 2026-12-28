# BlockBot (Block Blast Auto-Player)

Ứng dụng Android (Kotlin, Jetpack Compose, `minSdk 30`, `compileSdk 35`) tự chơi **Block Blast (`com.block.juggle`)**, chạy **hoàn toàn offline** và **không xin quyền Internet**.

## Tải APK từ GitHub Actions

1. Mở tab **Actions** trên repo này.
2. Chọn workflow **Build & Test BlockBlastBot** mới nhất có dấu tích xanh.
3. Kéo xuống mục **Artifacts** và tải **BlockBlastBot-debug-apk** (giải nén `.zip` để lấy `app-debug.apk`).

## Cài đặt trên Android

1. Cài file `app-debug.apk` (cho phép *"Cài đặt ứng dụng không xác định"*).
2. Trên Android 13/14/15 nếu bị chặn quyền Trợ năng (*"Cài đặt bị hạn chế"*): vào **Cài đặt → Ứng dụng → BlockBot → dấu 3 chấm `⋮` góc trên → Cho phép cài đặt bị hạn chế**.
3. Mở **BlockBot** → bấm **Mở Cài đặt Trợ năng** → bật **BlockBot Tự Chơi**.
4. Bấm **Mở Game** → chạm nút nổi **Bắt đầu** để bot tự chơi.

## Chạy test & Simulator / GA trên máy tính

```bash
# Chạy unit test (BlockSolver, BoardReader, GestureController)
./gradlew :solver:test :app:testDebugUnitTest

# Build APK debug
./gradlew :app:assembleDebug

# Chạy benchmark nghiêm ngặt 1.000 ván
./gradlew :simulator:run --args="simulate --games 1000"

# Chạy tối ưu trọng số bằng thuật toán di truyền (GA)
./gradlew :simulator:run --args="optimize --pop 24 --gens 12 --eval-games 40 --bench-games 1000"
```

## Kết quả Simulator (luật nghiêm ngặt, 37 khối classic độc lập)

- **Baseline (200 ván, heuristic-only):** ≥100 lượt: `93,00%` | ≥500 lượt: `69,00%` | ≥1000 lượt: `46,50%` | TB: `711,0` lượt
- **Sau wallTransitions + twoPlus3x3Bonus + GA (1.000 ván, heuristic-only):** ≥100 lượt: `95,00%` | ≥500 lượt: `73,30%` | ≥1000 lượt: `54,10%` | TB: `749,4` lượt (trung vị `1.000`)
