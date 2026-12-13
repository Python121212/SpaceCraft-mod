# SpaceCraft-mod

Minecraft **1.20.1 (Forge 47.x)** 用の最小構成 mod テンプレートです。

- Mod ID: `spacecraft`
- Java: 17 / Gradle Wrapper: 8.1.1 / ForgeGradle: 6.x
- パッケージ: `com.example.spacecraft`

## 構成

```
build.gradle                          # ForgeGradle 6 (最小構成)
settings.gradle
gradle.properties                     # バージョン等の定義
src/main/java/.../SpaceCraftMod.java  # mod 本体 (エントリポイント)
src/main/resources/META-INF/mods.toml # mod 定義
src/main/resources/pack.mcmeta        # リソースパック情報 (警告防止に必須)
.github/workflows/build.yml           # GitHub Actions で jar をビルド
```

## ビルド

### GitHub Actions（推奨）

`main` / 任意のブランチに push するだけで `Build Mod` ワークフローが実行され、
ビルドされた jar が以下に配置されます。

- リポジトリの `dist/` フォルダ（CI がコミット）
- Actions の Artifact (`spacecraft-mod-1.20.1`)

```bash
gh run watch            # 進捗確認
git pull                # dist/ の jar を取得
```

## リリース

タグを push すると GitHub Actions がビルドして GitHub Release を作成し、jar を添付します。

```bash
git tag -a v1.0.1 -m "SpaceCraft v1.0.1"
git push origin v1.0.1
# -> https://github.com/Python121212/SpaceCraft-mod/releases に jar が設置される
```

### ローカル

JDK 17 をインストールした上で:

```bash
./gradlew build
# -> build/libs/spacecraft-1.0.0.jar
```

作成した jar は `.minecraft/mods/` に Minecraft 1.20.1 + Forge 47.x で入れて動作します。
