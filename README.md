# Domain Shield
PCAPdroidとは独立したAndroid DNSフィルタリングアプリ。JDK17 / SDK35 / Gradle8.11.1 / AGP8.9.2。Android 11以降。

## 操作
初回にアプリ内でVPNの利用を承認。設定画面からON/OFFボタン表示を選び、他のアプリの上に重ねて表示する権限を許可。画面左端、ステータスバーの直下に48×48dpのタッチ領域（半透明の表示部分は42×36dp）のボタン（ONはオレンジ、OFFはグレー）を表示。ONでVPNとDNSチェック開始、OFFでVPN停止・通常通信に復帰。OFF中もオーバーレイだけは維持。設定画面または通知からボタンを隠せる。VPN許可が失われたらアプリ画面に戻って承認する。ステータスバー本体は変更しない。
ブラックリスト・ホワイトリストはアプリ内で編集。監視のみモードもアプリ内の設定。遮断時の応答方式は即時NXDOMAIN（初期値）またはDNSパケット破棄（無応答、再試行や待ち時間が発生する可能性あり）を選択できる。変更は次のDNS問い合わせから適用し、監視のみモードでは両方式とも遮断しない。通信ログから登録可能。ログはメモリに最大1000件。広告表示直前10秒のDNS候補抽出。

## フローティングブラウザ
左端のON/OFFを長押しすると、別Activityを起動せず画面サイズのWebViewを表示する。最上部のバーをドラッグすると上下左右に移動でき、画面外への見切れも許可する（端末のウィンドウ管理による制約はあり得る）。移動時はWebViewを再生成しない。短押しは従来どおり通信チェック切替。ブラウザ表示中はON/OFFを左下に移し、長押しでブラウザを閉じる。通知の「ブラウザを閉じる」からも終了できる。閉じるとON/OFFは左上に戻る。Google検索・URL入力・戻る/進む・再読み込み・ホーム・閲覧履歴（端末内40件、消去可能）に対応。URLバー直下の左端の×で閉じるとWebViewを破棄し、Cookieは保持する。外部アプリ起動・ダウンロード・ファイルアクセスは無効。Domain Shield自身はVPN対象外なので、このブラウザの通信も現行DNSフィルターの対象外。下のアプリがフォーカス喪失や遮蔽を検知して再生を停止する可能性がある。実機での動作・キーボード・再生継続は未確認。

## リストと画面
個別ルールは26件を初期登録（既存ユーザーには追加5件を移行）。AdAwayの公開hostsを元ファイルのまま同梱し、完全一致で照合する。個別ルール・許可ルールは従来どおりサブドメイン一致、許可優先。公開リストは設定で無効化可能（初期ON）。通信ログをメインに、設定・遮断・許可は別タブ。検索、遮断のみ、直前10秒、オレンジ表示、小型ボタンを利用可能。公開リストの表示は検索ごとに最大200件。

AdAway hosts: Kicelo, Dominik Schuermann and contributors, CC BY 3.0 (https://creativecommons.org/licenses/by/3.0/), https://github.com/AdAway/adaway.github.io/blob/master/hosts.txt ; upstream blob 1a93d810f516f6d85b76e9cf4243b4224282d44e. 原文の著作権表示・出典を保持。自動更新なし。

## ビルド
gradle :app:assembleDebug または GitHub Actions。DNS単体テストは javac -d out app/src/main/java/com/shinpstudio/domainshield/Dns.java tests/DnsTest.java に続けて java -ea -cp out com.shinpstudio.domainshield.DnsTest。

## 制約
合成IPv4 DNSへのUDP/53のみ取得し、通常DNSはCloudflare 1.1.1.1/1.0.0.1へ平文転送。上流DNSには問い合わせ名が送られる。その他の通信はルーティングしない。DoH/DoT、Private DNS、直接IP、DNSキャッシュ、共有広告ドメインは遮断できない場合がある。DNS TCP、切り詰め応答のTCPフォールバック、SNI/QUIC解析、アプリ別設定、リスト入出力、自動更新は未実装。企業ネットワークやローカル名解決には不向き。VPN同時利用不可。報酬広告の報酬は付与しない。ネットワーク切替・実機位置・消費電力・Androidのバックグラウンド制約は実機未検証。通信に問題が出たらOFFにする。
