# v0.4.42 候選版發布門檻

此分支只供 Android CI 與實車驗收；不得用來發布未驗收 APK。維持 v0.4.40 為正式更新。

1. Build APK、完整 JVM 測試、Lint 及 UI font layout 全綠。核對本次提交，不沿用 v0.4.40／0.4.41 或僅 Kotlin 18 項的結果。
2. ZX09 停車驗收：ACC 喚醒、導航通知、KKBOX 自動續播、方向盤原廠功能、FFT、125% 字級、地圖。另驗證 GPS 無速度／過期、短暫停等、抽屜打開後移動、喚醒觸碰不會操作底層。GPS 靜止不是 P 檔，不得描述為已確认排檔。比較 v0.4.40 與候選版的冷启动、ACC 和導航返回各至少 5 次。
3. 僅用既有正式憑證 B693…DD8；测试簽章不得覆蓋使用中的正式安装。正式 APK 必須通過 v2/v3、套件 tw.fitcar.launcher、版本 49、SHA-256，以及保留資料的覆蓋更新驗證。
4. 僅在上面均通過後，才更新 Release、Latest 和 update.json。無需合併 main 或 force push。

5. 依 [導航快照操作](nav-notification-snapshot-v0442.md) 驗證導航王、Google 地圖、私訊排除、關閉/清除與匯出。
