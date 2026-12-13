# SpaceCraft-mod

Minecraft **1.20.1 (Forge 47.x)** 向けのブロック物理化 mod です。

- Mod ID: `spacecraft`
- Java: 17 / Gradle Wrapper: 8.1.1 / ForgeGradle: 6.x
- 物理エンジン: Rapier 3D（Rust）をJNI経由で使用
- 初期対応ネイティブ環境: Windows x86_64、Android arm64-v8a

## 現在の機能

- Physics Assemblerは、設置時にプレイヤーの視線に最も近い6方向へ向きます。壁・床・天井など、どの面にも設置できます。
- 向いている隣接ブロックを右クリックで物理化します。
- 物理ブロックはRapierで重力・回転・衝突をシミュレーションし、プレイヤーが殴ると衝撃（Impulse）を受けて動きます。
- 物理化したブロックは、速度が十分に落ちてからPhysics Assemblerを再度操作すると、現在位置のブロックグリッドへ戻ります。
- ブロック状態とBlock EntityのNBTを保存し、解除時に復元します。ブロックの衝突形状からRapier Colliderを生成するため、通常ブロック以外の形状にも対応します。
- 移動中はブロックの通常モデルを描画します。チェストの中身や看板文字など、Block Entity固有の追加描画はまだ行いませんが、NBTは解除時まで保持します。
- Createや他modへの依存はありません。現在は**1ブロック単位**の物理化です。接着剤で複数ブロックをまとめる処理や、複数ブロック構造体の分割はまだ未実装です。

Physics Assemblerのアイテムアイコンには提供された画像を使用しています。

## ビルド

GitHub ActionsはWindows用DLLとAndroid arm64用共有ライブラリを別々にビルドし、それらを含むmod jarを作成します。バージョンタグではjarをGitHub Releaseへ掲載し、workflow dispatchの`release_tag`入力を使うと既存Releaseのjarを更新できます。ブランチビルドではjarを`dist/`にも配置します。

ローカルではJDK 17で通常のJavaソースをビルドできます。

```bash
./gradlew build
```

ただし、物理シミュレーションを実行するには、実行環境に合うネイティブライブラリをjarの`natives/`に含める必要があります。Rust側は`native/`にあります。Android版の手動ビルドにはAndroid NDKと`cargo-ndk`が必要です。

## インストール

Minecraft 1.20.1 + Forge 47.x の`mods/`フォルダにjarを入れてください。現在、物理演算のネイティブ実行環境としてWindows x86_64とAndroid arm64-v8aを対象にしています。
