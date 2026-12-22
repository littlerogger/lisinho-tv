<div align="center">

# 📺 Lisinho TV

### A tela inicial que a sua TV merecia.

Clima, filmes e séries em alta, futebol, NBA, notícias e os seus apps, tudo numa tela limpa e rápida.<br>
**Um launcher, três plataformas:** TV Box Android, Amazon Fire TV e TV LG (webOS).

![TV Box](https://img.shields.io/badge/TV_Box-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Fire TV](https://img.shields.io/badge/Fire_TV-FF9900?style=for-the-badge&logo=amazon&logoColor=white)
![webOS](https://img.shields.io/badge/LG-webOS-A50034?style=for-the-badge&logo=lg&logoColor=white)
![Sem Gradle](https://img.shields.io/badge/build-sem_Gradle-5cc8ff?style=for-the-badge)

[🌐 **Página do projeto**](https://lisinho.vercel.app/) &nbsp;·&nbsp;
[📥 **Baixar**](../../releases) &nbsp;·&nbsp;
[🔨 **Compilar**](#-como-compilar)

<br>

<img src="docs/screenshots/firetv-home.jpg" alt="Tela inicial do Lisinho TV no Fire TV" width="100%">

<sub>Tela inicial no Fire TV: relógio, clima, o destaque da semana com <b>Assistir no RTV</b> e os seus apps favoritos.</sub>

</div>

---

## ✨ Por que usar

<table>
<tr>
<td width="50%" valign="top">

### 🕑 Tudo de relance
Relógio grande, data e **clima da sua cidade**. Um OK no clima abre a previsão hora a hora e da semana, com a chance de chuva.

</td>
<td width="50%" valign="top">

### 🔥 O que está bombando
O **Top 10 da semana** e o que está **nos cinemas**, com nota, classificação, trailer e *onde assistir* (via [TMDB](https://www.themoviedb.org/)). O que interessar vai para a **Minha lista**.

</td>
</tr>
<tr>
<td valign="top">

### 🎬 Do pôster ao play
A **tela de detalhes** mostra arte, sinopse, elenco e títulos parecidos. Com o RTV instalado, o botão **Assistir no RTV** abre **direto na página do filme ou da série**, sem procurar de novo.

</td>
<td valign="top">

### ⚽ Placar sem sair do sofá
**Futebol** (Brasileirão, Champions e ligas europeias) e **NBA**, com horários e placares (via ESPN). Cada jogo abre uma tela própria, e dá para **seguir o seu time** e ser avisado quando ele for jogar.

</td>
</tr>
<tr>
<td valign="top">

### 📱 Seus apps, do seu jeito
Os favoritos ficam **no topo**, com os ícones originais. Os outros aparecem em **Todos os apps**, e os que você não usa ficam escondidos.

</td>
<td valign="top">

### ⚙️ Opções fora do caminho
**Liberar memória**, voltar à tela da Amazon e os **Ajustes** ficam no **fim da lista**. Nos Ajustes você escolhe as fileiras, os apps, os times e o tema das notícias.

</td>
</tr>
</table>

E ainda: 📰 **notícias do g1** com foto e QR code para ler no celular, e 🌙 **modo ambiente**, que troca a tela parada por cenas de filmes com relógio e clima.

> As telas e recursos acima são os do **Fire TV** e da **TV LG**. A versão TV Box ainda usa o visual anterior.

---

## 🖼️ Por dentro

<div align="center">

| 🔥 Top 10 da semana | 🎬 Detalhe do título |
|:---:|:---:|
| <img src="docs/screenshots/firetv-posters.jpg" alt="Fileira com o Top 10 da semana"> | <img src="docs/screenshots/firetv-detalhe.jpg" alt="Tela de detalhes de um filme"> |
| **🏀 NBA e ⚽ futebol** | **📊 Tela do jogo** |
| <img src="docs/screenshots/firetv-esportes.jpg" alt="Fileiras da NBA e do futebol"> | <img src="docs/screenshots/firetv-jogo.jpg" alt="Tela de um jogo da NBA com os destaques dos times"> |
| **🌦️ Previsão do tempo** | **📰 Notícia com QR code** |
| <img src="docs/screenshots/firetv-clima.jpg" alt="Previsão hora a hora e da semana"> | <img src="docs/screenshots/firetv-noticia.jpg" alt="Notícia aberta, com QR code para ler no celular"> |
| **📱 Todos os apps** | **🌙 Modo ambiente** |
| <img src="docs/screenshots/firetv-apps.jpg" alt="Grade com todos os apps"> | <img src="docs/screenshots/firetv-ambiente.jpg" alt="Modo ambiente com relógio e clima sobre a cena de um filme"> |

**📺 Na TV LG (webOS)**

<img src="docs/screenshots/webos-home.jpg" alt="Tela inicial na TV LG" width="100%">

| 🎬 Detalhe do título | ⚙️ Ajustes |
|:---:|:---:|
| <img src="docs/screenshots/webos-detalhe.jpg" alt="Tela de detalhes de um filme na TV LG"> | <img src="docs/screenshots/webos-ajustes.jpg" alt="Painel de Ajustes na TV LG"> |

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

<details open>
<summary><b>🔥 Fire TV</b></summary>

> ℹ️ O Fire TV **não deixa trocar a tela inicial**. O Lisinho Fire contorna isso com um serviço de acessibilidade (**"Lisinho Fire - tela inicial"**): quando a tela da Amazon aparece, ele abre o Lisinho no lugar. Esse serviço precisa ser **ligado uma vez**. Sem ele, o app funciona, mas o botão Home continua indo para a tela da Amazon.

**Antes de tudo, na TV:** ligue as opções de desenvolvedor. Vá em **Configurações → Minha Fire TV → Sobre** e clique **7 vezes** no nome do aparelho. Depois, em **Configurações → Minha Fire TV → Opções do desenvolvedor**, ligue a **Depuração ADB** e **Apps de fontes desconhecidas**.

#### Jeito 1: pelo PC, com um comando (recomendado)

Com o [ADB](https://developer.android.com/tools/releases/platform-tools) no PC, rode na pasta do projeto:

```powershell
.\firetv\instalar.ps1 -Ip 192.168.x.x            # instala e já liga como tela inicial
.\firetv\instalar.ps1 -Ip 192.168.x.x -Limpar    # e ainda desativa propaganda, rastreamento e o descanso de tela da Amazon
```

O script baixa a última versão (ou usa o APK que você compilou), instala, **liga o serviço da tela inicial** e abre o launcher. Na primeira vez, aceite o pedido de depuração que aparece na TV. O IP da TV fica em **Configurações → Minha Fire TV → Sobre → Rede**.

#### Jeito 2: só pela TV, sem PC

1. Instale o app **Downloader** pela loja da Amazon e baixe o `LisinhoFire.apk` da aba [Releases](../../releases/latest).
2. Abra o **Lisinho Fire**. Ele mostra uma tela explicando o próximo passo; aperte **Abrir acessibilidade**.
3. Escolha **Lisinho Fire - tela inicial** e ligue.

> Se o serviço não aparecer na lista de acessibilidade (acontece em algumas versões do Fire OS), use o Jeito 1 ou rode estes dois comandos ADB:
> ```
> adb shell settings put secure enabled_accessibility_services com.lisinho.fire/com.lisinho.fire.HomeGuard
> adb shell settings put secure accessibility_enabled 1
> ```

Enquanto o serviço estiver desligado, o launcher mostra o botão **Ativar como tela inicial** em **Opções**, no fim da tela. Para ver a tela original da Amazon, use o botão **Tela da Amazon** (fica liberada por 5 minutos).

#### Limpeza da Amazon (opcional)

Em [`firetv/debloat/`](firetv/debloat): `aplicar.ps1` desativa os apps de propaganda, rastreamento e tutoriais da [lista](firetv/debloat/debloat-lista.txt) e desliga o descanso de tela do Fire TV, que entrava por cima do modo ambiente do Lisinho (depois dele, a TV apaga). `restaurar.ps1` reativa tudo. Nada é apagado.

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

**Ícones dos apps:** na primeira vez que o Lisinho abrir, a TV pergunta se ele pode acessá-la. Aceite com o controle: assim ele recebe a lista de apps instalados com os ícones originais, e um app instalado depois aparece sozinho (fica nos Ajustes para você escolher se vai para "Seus apps"). Se recusar, ele usa uma lista padrão com cores e nomes; para perguntar de novo, use **Atualizar**, em **Opções**, no fim da tela.

</details>

### 🔄 Atualização automática

Depois de instalado uma vez, o Lisinho se atualiza pela **última [Release](../../releases/latest)** do GitHub:

- **LG webOS (a partir da 1.1.0):** o app que a TV abre é um carregador (`webos/app/index.html`). Ele confere a versão da LG na última Release e, se for mais nova, baixa o app e guarda uma cópia. A TV atualiza sozinha, sem reinstalar nada. Sem internet, usa a última cópia guardada. Se houver versão nova com a TV ligada, ele recarrega quando ninguém mexe no controle há 2 minutos.
- **Fire TV (a partir da 1.2.0):** o app procura versão nova ao abrir e a cada 12 horas. Também dá para procurar em **Ajustes → Procurar atualização**. Quando acha, oferece atualizar, baixa o APK e o Fire TV pede uma confirmação: escolha **Instalar**. Configurações e a tela inicial continuam.

**Para publicar uma atualização:** suba a versão (`webos/app/appinfo.json` e/ou `firetv/launcher/AndroidManifest.xml`), envie para o GitHub e crie uma Release nova com o `LisinhoFire.apk` anexado.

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

- 🔑 **Filmes e séries funcionam sem configurar nada.** As TVs buscam pela ponte do Lisinho no Vercel (`docs/api/tmdb.js`), que usa a chave do projeto guardada no painel do Vercel, nunca no código.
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
│   ├── instalar.ps1    # Instala e liga como tela inicial (1 comando)
│   ├── launcher/       # Launcher Lisinho Fire (Android)
│   └── debloat/        # Scripts p/ desativar apps da Amazon
├── webos/              # Launcher LG (webOS)
│   ├── app/            # Interface (HTML/JS/CSS + ícones)
│   └── service/        # Serviço de apoio (busca de dados)
└── docs/               # Página do projeto e capturas de tela
    └── api/tmdb.js     # Ponte para o TMDB no Vercel (a chave fica no painel)
```

---

<div align="center">

**Dados:** [TMDB](https://www.themoviedb.org/) · ESPN · g1 · Open-Meteo<br>
<sub>Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB.</sub>

<br>

<sub>Feito com carinho para a TV lá de casa. 🛋️</sub>

</div>
