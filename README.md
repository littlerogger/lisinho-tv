# Lisinho TV

Launcher personalizado para TV: clima, filmes e séries em alta (TMDB), futebol e NBA (ESPN), notícias do g1, seus apps e uma tela de detalhes com a arte do título que abre direto no app de IPTV.

| Pasta | Plataforma | Pacote |
|---|---|---|
| [`tvbox/`](tvbox) | TV Box Android | `com.lisinho.launcher` |
| [`firetv/launcher/`](firetv/launcher) | Fire TV (Lisinho Fire) | `com.lisinho.fire` |
| [`firetv/debloat/`](firetv/debloat) | Fire TV — remoção de apps da Amazon | — |
| [`webos/`](webos) | TV LG webOS | `com.lisinho.lg` |

Os APKs e o IPK prontos ficam na aba **Releases**.

![Fire TV](docs/screenshots/firetv-home.png)
![webOS](docs/screenshots/webos-home.png)

## TV Box e Fire TV (Android)

Compilados sem Gradle, direto com as ferramentas do Android SDK (aapt2, javac, d8, apksigner):

```powershell
.\tvbox\build.ps1
.\firetv\launcher\build.ps1
```

Ajuste no topo de cada `build.ps1` os caminhos do Android SDK (build-tools 36.1.0, platform android-36) e do JDK 21.

As duas versões usam a mesma chave `tvbox/lisinho.keystore`. Ela **não está no repositório**; `tvbox\build.ps1` gera uma nova se não existir. Com uma chave diferente, a atualização não instala por cima da versão já instalada: é preciso desinstalar antes.

A chave da API do TMDB não fica no código: é digitada no launcher ou enviada pelo celular (o launcher abre uma pagininha na rede local para colar a chave).

### Debloat do Fire TV

`firetv/debloat/debloat-lista.txt` lista os apps desativados via ADB; `restaurar.ps1` reativa todos. Troque o IP no início do script pelo da sua Fire TV.

## webOS (LG)

```bash
ares-package webos/app webos/service
ares-install -d tv com.lisinho.lg_*.ipk
```

Para virar a tela inicial (botão Home), a TV precisa de root com o Homebrew Channel e o app [Home Chooser](https://github.com/webosbrew/home-chooser). O `appinfo.json` já declara `"appCategory": ["home"]`, que é o que o Home Chooser exige. A organização dos apps (menu Ajustes → Organizar apps) fica salva na própria TV.
