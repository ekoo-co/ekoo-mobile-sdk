# Android Quickstart

Ce guide documente l'integration Android actuelle du SDK dans ce monorepo.

## Etat Actuel

- Le SDK Android vit dans [mobile/android-sdk](../../mobile/android-sdk).
- L'app de demonstration cliente vit dans [mobile/demo-android](../../mobile/demo-android).
- Le SDK n'est pas encore publie sur un registry Maven prive/public.
- L'integration supportee aujourd'hui est une integration via artefact Maven local publie depuis le monorepo.

## Prerequis

- Android Studio recent
- JDK 17
- Android SDK installe localement

## 1. Configurer Le SDK

L'API publique Android commence par une configuration globale.

Reference:
- [EkooSdk.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/EkooSdk.kt)

```kotlin
import co.ekoo.sdk.EkooEnvironment
import co.ekoo.sdk.EkooLogEvent
import co.ekoo.sdk.EkooSdk

EkooSdk.configure(
	environment = if (BuildConfig.DEBUG) EkooEnvironment.Preproduction else EkooEnvironment.Production,
	websiteId = "website_123",
	apiKey = null,
	sessionIdProvider = { "session-demo-001" },
	logger = { event: EkooLogEvent ->
		println("${event.level}: ${event.message}")
	}
)
```

Champs requis:
- `websiteId`

Champs optionnels:
- `environment` : où le SDK lit les widgets et envoie ses statistiques. `Production` par défaut (`https://app.ekoo.co`), `Preproduction` (`https://app.ekoo.dev`) pour essayer une config avant sa mise en ligne, ou un autre serveur (`Custom`, ou `baseUrl` comme avant)
- `widgetVersion` : `V4` par défaut, ou `V5`
- `apiKey`
- `sessionIdProvider`
- `logger`

Rappeler `configure` change d'environnement pour les widgets chargés ensuite : pour tout basculer (un choix Production / Préproduction dans l'app), réafficher les widgets de l'écran.

## 2. Rendre Le Widget

Le composant Compose public est:
- [EkooWidget.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/ui/EkooWidget.kt)

Les options et evenements publics sont:
- [EkooWidgetModels.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/model/EkooWidgetModels.kt)

```kotlin
import androidx.compose.runtime.Composable
import co.ekoo.sdk.model.EkooWidgetEvent
import co.ekoo.sdk.model.EkooWidgetOptions
import co.ekoo.sdk.ui.EkooWidget

@Composable
fun ProductScreen(productId: String) {
	EkooWidget(
		productId = productId,
		locale = "fr",
		variant = "default",
		options = EkooWidgetOptions(
			showTranscript = true,
			autoplay = false
		),
		onEvent = { event: EkooWidgetEvent ->
			println(event)
		}
	)
}
```

Options actuellement exposees:
- `reviewId`
- `autoplay`
- `showTranscript`
- `alwaysOpen`
- `listPage` : l'ecran est une liste de produits (comme `is-a-list-page` sur le web). Plusieurs widgets sur un meme ecran en font une liste de toute facon, mais seulement une fois le deuxieme charge : avec `listPage`, les stats du premier widget sont deja marquees `isList`

Plusieurs widgets sur un ecran comptent comme une seule page, comme le widget web 4.0.0 : une session, `printed` et `seen` une fois par produit, un seul `exit`. Un seul widget joue a la fois dans l'app.

## 3. Integration Locale Dans Une App Cliente

Tant que le SDK n'est pas publie sur un registry prive, l'integration recommandee est:
- publier le SDK dans `mavenLocal()`
- consommer l'artefact Maven depuis l'app cliente

Exemple reel:
- [mobile/demo-android/settings.gradle.kts](../../mobile/demo-android/settings.gradle.kts)
- [mobile/demo-android/gradle.properties](../../mobile/demo-android/gradle.properties)

```kotlin
dependencyResolutionManagement {
	repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
	repositories {
		mavenLocal()
		google()
		mavenCentral()
	}
}
```

Puis dans le module applicatif:
- [mobile/demo-android/app/build.gradle.kts](../../mobile/demo-android/app/build.gradle.kts)

```kotlin
dependencies {
	implementation("co.ekoo:sdk:${providers.gradleProperty("EKOO_SDK_VERSION").get()}")
}
```

Dry-run local du SDK avant build de l'app:

```bash
cd mobile/android-sdk
./gradlew :sdk:publishReleasePublicationToMavenLocal --console=plain --stacktrace
```

## 4. Flux Supporte Aujourd'hui

Le SDK Android actuel fait deja:
- chargement produit via `/ws/websites/:websiteId/products/:productId`
- resolution review/variation
- rendu Compose minimal
- lecture audio native via `MediaPlayer`
- emission d'evenements widget
- envoi des stats `printed`, `seen`, `played-*`, `exit`

References:
- [ProductService.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/network/ProductService.kt)
- [WidgetResolver.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/ui/WidgetResolver.kt)
- [WidgetViewModel.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/ui/WidgetViewModel.kt)
- [StatsService.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/stats/StatsService.kt)
- [AndroidMediaPlayer.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/audio/AndroidMediaPlayer.kt)

## 5. App De Demo

L'app de demo est le meilleur point d'entree pour un integrateur interne.

Reference:
- [MainActivity.kt](../../mobile/demo-android/app/src/main/java/co/ekoo/demo/MainActivity.kt)

Elle permet de:
- saisir `baseUrl`
- saisir `websiteId`
- saisir `productId`, `locale`, `variant`
- configurer le SDK
- rendre le widget
- visualiser les evenements emis

Build local:

```bash
cd mobile/demo-android
./gradlew :app:assembleDebug --console=plain --stacktrace
```

APK genere:
- [app-debug.apk](../../mobile/demo-android/app/build/outputs/apk/debug/app-debug.apk)

## 6. Evenements A Observer

Les callbacks exposes remontent notamment:
- `VISIBLE`
- `HIDDEN`
- `PLAY_STARTED`
- `PLAY_MILESTONE`
- `PLAY_PAUSED`
- `PLAY_STOPPED`
- `TRANSCRIPT_OPENED`
- `TRANSCRIPT_CLOSED`
- `ERROR`

Reference:
- [EkooWidgetModels.kt](../../mobile/android-sdk/sdk/src/main/java/co/ekoo/sdk/model/EkooWidgetModels.kt)

## 7. Limitations Actuelles

- pas encore de publication Maven
- UI Compose encore minimale par rapport au widget web standalone
- l'API publique peut encore bouger tant que la publication du SDK n'est pas figee

## 8. Verification

Commandes utiles:

```bash
cd mobile/android-sdk
./gradlew test --console=plain --stacktrace
```

```bash
cd mobile/demo-android
./gradlew :app:assembleDebug --console=plain --stacktrace
```
