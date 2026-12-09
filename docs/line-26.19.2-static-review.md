# LINE 26.19.2 静的検証

対象は端末から取得した LINE 26.19.2（261920183）の base APK。SHA-256 は 8c1cff90dd393dd96cc159ef72e22d0bd72d0d583f3d452f8f18995fe6dfcdb7。

## 実装

26.19.2専用の対応表を登録し、設定、トーク、通知、フォント、プロフィール、通話、Composeとリソースの参照先を更新した。

- ChatHistoryActivity.qから取得するViewModelのu()がgetChatId()を返すことを確認。
- 既読送信はtn3.eからLegacyTalkServiceClientImpl.L0へ到達する。
- プロフィール装飾の選択、編集状態、リセットと保存抑止を新しいメソッドへ接続。プロフィール解析データのコンストラクター変更にも対応。
- SessionJNIImplのB0がnAudioStreamSetMute、P1がnSessionReleaseを呼ぶことを確認。
- 通話中の音声入力UIの入口はro1.k2.q0(boolean)。旧p0は引数なしの終了処理に変わっているため参照を修正。
- 外部カメラ判定はuh2.j.e()、検索欄のView取得はui1.e.d()へ修正。
- arm64のlibandromeda.soは26.18.2と同じSHA-256であり、録音コールバックのシンボルと命令列も一致。

ヘッダーの戻るボタンはsetUpButtonOnClickListener$common_libsとsetUpButtonVisibility$common_libsへ更新。プロフィールの選択フレーム更新はgp6.s0.G(String)へ接続した。

## 検査

実APKの宣言225件を検査するマニフェストを添付した。77件のHook・ポリシーファイルについて、設定クラス135件と直接メソッド16件の照合も行った。間接呼び出しは主要経路のメソッド本体とフィールド型を確認した。

単体テスト94件、Spotless、Android Lint、APKビルドを実行する。静的検証では実行時の全機能動作を保証できず、端末上の操作テストは未実施。

再現コマンド

    python scripts/Verify-LineApk.py <base.apk> docs/line-26.19.2-audit-mappings.json
    python scripts/Audit-LineHookTargets.py <base.apk> Version26192
    ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug

公開用ソースとAPKは時計連携を含まない構成で作成する。
