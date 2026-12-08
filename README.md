<div align="center">

# 📺 Lisinho TV

**Um launcher único, três telas.** Uma tela inicial limpa e rápida para TV Box, Fire TV e TV LG (webOS) — com clima, filmes e séries em alta, futebol, NBA, notícias e os seus apps logo à mão.

![Plataformas](https://img.shields.io/badge/TV_Box-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Fire TV](https://img.shields.io/badge/Fire_TV-FF9900?style=for-the-badge&logo=amazon&logoColor=white)
![webOS](https://img.shields.io/badge/LG-webOS-A50034?style=for-the-badge&logo=lg&logoColor=white)
![Licença](https://img.shields.io/badge/uso-pessoal-blue?style=for-the-badge)

### 🌐 [**Ver a página do projeto →**](https://littlerogger.github.io/lisinho-tv/)

</div>

---

## ✨ O que ele faz

- 🕑 **Relógio e clima** da sua cidade, com a previsão dos próximos dias
- 🔥 **Filmes e séries em alta** da semana, lançamentos nos cinemas e *onde assistir* (via [TMDB](https://www.themoviedb.org/))
- ⚽ **Futebol** e 🏀 **NBA** com os próximos jogos (via ESPN)
- 📰 **Notícias** passando na parte de baixo (g1)
- 🎬 **Tela de detalhes** com a arte do título, nota e sinopse — e um botão que **abre direto no seu app de IPTV** já na busca certa
- 📱 **Seus apps** em destaque, com os ícones originais, na ordem que você quiser
- ⚙️ Ferramentas de sistema: liberar memória, atualizar e abrir a TV ao vivo

---

## 🖼️ Telas

| Tela inicial (Fire TV) | Detalhe do título |
|:---:|:---:|
| ![Home Fire TV](docs/screenshots/firetv-home.jpg) | ![Detalhe](docs/screenshots/firetv-detalhe.jpg) |

| Tela inicial (LG webOS) | Filmes e séries em alta |
|:---:|:---:|
| ![Home webOS](docs/screenshots/webos-home.jpg) | ![Em alta](docs/screenshots/firetv-posters.jpg) |

---

## 📦 As três versões

| Pasta | Plataforma | Tecnologia | Pacote |
|---|---|---|---|
| [`tvbox/`](tvbox) | TV Box Android | App nativo (WebView) | `com.lisinho.launcher` |
| [`firetv/launcher/`](firetv/launcher) | Amazon Fire TV | App nativo (WebView) | `com.lisinho.fire` |
| [`firetv/debloat/`](firetv/debloat) | Fire TV | Scripts ADB | — |
| [`webos/`](webos) | TV LG (webOS) | App web (Enyo/HTML) | `com.lisinho.lg` |

> 📥 Os **APKs** e o **IPK** já prontos para instalar ficam na aba **[Releases](../../releases)**.

---

## 🔨 Como compilar

### TV Box e Fire TV (Android)

Compilados **sem Gradle**, direto com as ferramentas do Android SDK (`aapt2`, `javac`, `d8`, `apksigner`):

```powershell
.\tvbox\build.ps1
.\firetv\launcher\build.ps1
```

No topo de cada `build.ps1`, ajuste os caminhos do **Android SDK** (build-tools `36.1.0`, platform `android-36`) e do **JDK 21**.

> 🔑 As duas versões Android usam a mesma chave `tvbox/lisinho.keystore`. Ela **não está no repositório** (é secreta); o `tvbox\build.ps1` gera uma nova na primeira vez. Com uma chave diferente, a atualização não instala por cima da versão já instalada — é preciso desinstalar antes.

### LG webOS

```bash
ares-package webos/app webos/service
ares-install -d tv com.lisinho.lg_*.ipk
```

Para o launcher virar a **tela inicial de verdade** (botão Home), a TV precisa de root com o [Homebrew Channel](https://github.com/webosbrew/webos-homebrew-channel) e do app [Home Chooser](https://github.com/webosbrew/home-chooser). O `appinfo.json` já declara `"appCategory": ["home"]`, que é o que o Home Chooser exige.

---

## 🔒 Privacidade

- A **chave da API do TMDB não fica no código**: é digitada na própria TV ou enviada pelo celular — o launcher abre uma pagininha na sua rede local só para você colar a chave.
- Sem chaves, senhas ou tokens no repositório. O IP da TV usado nos scripts é só um exemplo de rede local (`192.168.x.x`), que você troca pelo seu.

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
└── docs/               # Página e capturas de tela
```

---

<div align="center">
<sub>Feito com carinho para a TV lá de casa. 🛋️</sub>
</div>
