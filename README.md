# Domain Shield (0.1 prototype)
独立Androidアプリ。PCAPdroidは変更しない。Java 17 / Android SDK 35 / AGP 8.9.2 / Gradle 8.11.1。

## ビルド
Android Studioでルートを開き、SDK 35とJDK 17を使用する。または Gradle 8.11.1 をインストールして `gradle :app:assembleDebug`。GitHub Actions の debug build ワークフローでもAPK生成を試行できる。ローカルではAndroid SDK/Gradleが無いためAPKビルド未実施。

## 方式
VpnServiceで合成IPv4 DNSサーバーへのUDP/53のみを受ける。その他の通信はVPNにルーティングしない。通常のDNSをCloudflare 1.1.1.1（失敗時1.0.0.1）に平文UDPで転送する。上流に端末のDNS問い合わせ名が送られる。ルートドメインとサブドメインの一致で遮断、許可が優先、NXDOMAINを返す。初期リストは独自の少数のドメイン候補。誤遮断時は許可リストへ。ログはメモリ内最大1000件。広告が出たボタンで直前10秒のDNS問い合わせを表示（先読みされた広告は特定できないことがある）。

## 未対応・制約
- Android実機動作、VPN開始/停止、IPv6、Private DNS、ネットワーク切替、電池消費は未検証。接続先のIPアドレス全体を遮断する方式ではない。
- DNS over TCP、切り詰め応答のTCPフォールバック、DoH/DoT、アプリ内独自DNS、直接IP接続、SNI/QUIC解析、アプリ別設定、リスト入出力、公開ブロックリスト自動更新は未実装。DNS TCPが必要な問い合わせは失敗する可能性がある。
- VPNを同時に使用できない。既存VPNを停止してから使用すること。Private DNSの設定やキャッシュにより回避される場合がある。広告と本体の同一配信元は識別できない。報酬広告の視聴報酬は付与しない。
- 通信が不安定なら直ちに停止する。平文DNSのため機密用途には不適切。企業ネットワーク・ローカル名解決には不向き。

## テスト
`javac -d out app/src/main/java/com/shinpstudio/domainshield/Dns.java tests/DnsTest.java` に続けて `java -ea -cp out com.shinpstudio.domainshield.DnsTest`。Android依存部分は対象外。
