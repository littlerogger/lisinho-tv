<div align="center">

# 📺 Lisinho TV

### A tela inicial que a sua TV merecia.

Clima, filmes e séries em alta, futebol, NBA, notícias e os seus apps, tudo numa tela limpa e rápida.<br>
**Um launcher, três plataformas:** TV Box Android, Amazon Fire TV e TV LG (webOS).

![TV Box](https://img.shields.io/badge/TV_Box-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Fire TV](https://img.shields.io/badge/Fire_TV-FF9900?style=for-the-badge&logo=amazon&logoColor=white)
![webOS](https://img.shields.io/badge/LG-webOS-A50034?style=for-the-badge&logo=lg&logoColor=white)
![Sem Gradle](https://img.shields.io/badge/build-sem_Gradle-5cc8ff?style=for-the-badge)

[🌐 **Página do projeto**](https://littlerogger.github.io/lisinho-tv/) &nbsp;·&nbsp;
[📥 **Baixar**](../../releases) &nbsp;·&nbsp;
[🔨 **Compilar**](#-como-compilar)

<br>

<img src="docs/screenshots/firetv-home.jpg" alt="Tela inicial do Lisinho TV no Fire TV" width="100%">

<sub>Tela inicial no Fire TV: relógio, clima com previsão, destaque da semana e os seus apps favoritos.</sub>

</div>

---

## ✨ Por que usar

<table>
<tr>
<td width="50%" valign="top">

### 🕑 Tudo de relance
Relógio grande, data e **clima da sua cidade** com a previsão dos próximos dias e a chance de chuva.

</td>
<td width="50%" valign="top">

### 🔥 O que está bombando
**Filmes e séries em alta** da semana e **lançamentos nos cinemas**, com nota e pôster (via [TMDB](https://www.themoviedb.org/)).

</td>
</tr>
<tr>
<td valign="top">

### 🎬 Do pôster ao play
A **tela de detalhes** mostra arte, nota, gêneros, sinopse e *onde assistir*, e um botão **abre direto no seu app de IPTV** já na busca certa.

</td>
<td valign="top">

### ⚽ Placar sem sair do sofá
**Futebol** (Brasileirão, Champions e ligas europeias) e **NBA**, com horários, resultados e campanha dos times (via ESPN).

</td>
</tr>
<tr>
<td valign="top">

### 📱 Seus apps, do seu jeito
Os favoritos ficam **no topo**, com os ícones originais. Os outros aparecem em **Todos os apps**, e os que você não usa ficam escondidos.

</td>
<td valign="top">

### ⚙️ Opções fora do caminho
**Liberar memória**, voltar à tela da Amazon, ajustes e apps ocultos ficam no **fim da lista**: à mão quando precisar, longe quando não.

</td>
</tr>
</table>

E ainda: 📰 **notícias do g1** passando na parte de baixo da tela.

---

## 🖼️ Por dentro

<div align="center">

| 🔥 Em alta na semana e nos cinemas | 🎬 Detalhe do título |
|:---:|:---:|
| <img src="docs/screenshots/firetv-posters.jpg" alt="Fileiras de filmes e séries em alta"> | <img src="docs/screenshots/firetv-detalhe.jpg" alt="Tela de detalhes de um filme"> |
| **⚽ Futebol e 🏀 NBA** | **📱 Todos os apps e ⚙️ Opções** |
| <img src="docs/screenshots/firetv-esportes.jpg" alt="Jogos de futebol e NBA"> | <img src="docs/screenshots/firetv-apps.jpg" alt="Grade de apps e botões de opções"> |

| 📺 Tela inicial na TV LG (webOS) |
|:---:|
| <img src="docs/screenshots/webos-home.jpg" alt="Tela inicial na TV LG" width="80%"> |

</div>

---

## 📦 As três versões

| | Plataforma | Pasta | Tecnologia | Pacote |
|:---:|---|---|---|---|
| 🤖 | **TV Box Android** | [`tvbox/`](tvbox) | App nativo (WebView) | `com.lisinho.launcher` |
| 🔥 | **Amazon Fire TV** | [`firetv/launcher/`](firetv/launcher) | App nativo (Java) | `com.lisinho.fire` |
| 🧹 | Fire TV: limpeza | [`firetv/debloat/`](firetv/debloat) | Scripts ADB | — |
| 📺 | **TV LG (webOS)** | [`webos/`](webos) | App web (Enyo/HTML) | `com.lisinho.lg` |

> 📥 Os **APKs** e o **IPK** prontos para instalar ficam na aba **[Releases](../../releases)**.

---

## 🚀 Instalar

<details>
<summary><b>🔥 Fire TV</b></summary>

1. Na TV: **Configurações → Minha Fire TV → Opções do desenvolvedor → Depuração ADB** ligada.
2. No PC, com o [ADB](https://developer.android.com/tools/releases/platform-tools):

```powershell
adb connect 192.168.x.x:5555
adb install -r LisinhoFire.apk
```

3. Para tirar os apps da Amazon do caminho, veja os scripts em [`firetv/debloat/`](firetv/debloat).

</details>

<details>
<summary><b>🤖 TV Box Android</b></summary>

Instale o APK (pelo ADB ou por um app como o Downloader) e escolha o **Lisinho** como tela inicial quando o Android perguntar.

</details>

<details>
<summary><b>📺 TV LG (webOS)</b></summary>

```bash
ares-package webos/app webos/service
ares-install -d tv com.lisinho.lg_*.ipk
```

Para virar a **tela inicial de verdade** (botão Home), a TV precisa de root com o [Homebrew Channel](https://github.com/webosbrew/webos-homebrew-channel) e do app [Home Chooser](https://github.com/webosbrew/home-chooser). O `appinfo.json` já declara `"appCategory": ["home"]`, que é o que o Home Chooser exige.

</details>

---

## 🔨 Como compilar

As versões Android são compiladas **sem Gradle**, direto com as ferramentas do Android SDK (`aapt2`, `javac`, `d8`, `apksigner`). É rápido e não precisa de Android Studio.

```powershell
copy config.example.ps1 config.local.ps1   # ajuste os caminhos do SDK e do JDK
.\tvbox\build.ps1
.\firetv\launcher\build.ps1
```

**Requisitos:** Android SDK (build-tools `36.1.0`, platform `android-36`) e JDK 21. Os caminhos vêm das variáveis `ANDROID_HOME` / `JAVA_HOME` ou do `config.local.ps1`, que não vai para o Git.

> 🔑 As duas versões Android usam a mesma chave `tvbox/lisinho.keystore`. Ela **não está no repositório** (é secreta), e o `tvbox\build.ps1` gera uma nova na primeira vez. Com uma chave diferente, a atualização não instala por cima da versão antiga: é preciso desinstalar antes.

---

## 🔒 Privacidade

- 🔑 A **chave da API do TMDB não fica no código**. Você digita na própria TV ou manda pelo celular: o launcher abre uma pagininha na sua rede local só para colar a chave.
- 🚫 Nada de chaves, senhas ou tokens no repositório. O IP da TV nos scripts é só um exemplo (`192.168.x.x`).
- 📍 A cidade do clima é descoberta pela conexão e não fica salva em lugar nenhum fora da TV.

---

## 📁 Estrutura

```
lisinho-tv/
├── tvbox/              # Launcher TV Box (Android)
│   ├── src/            # Código Java
│   ├── res/            # Recursos
│   └── build.ps1       # Compila o APK
├── firetv/
│   ├── launcher/       # Launcher Lisinho Fire (Android)
│   └── debloat/        # Scripts p/ desativar apps da Amazon
├── webos/              # Launcher LG (webOS)
│   ├── app/            # Interface (HTML/JS/CSS + ícones)
│   └── service/        # Serviço de apoio (proxy/chave)
└── docs/               # Página do projeto e capturas de tela
```

---

<div align="center">

**Dados:** [TMDB](https://www.themoviedb.org/) · ESPN · g1 · Open-Meteo<br>
<sub>Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB.</sub>

<br>

<sub>Feito com carinho para a TV lá de casa. 🛋️</sub>

</div>
