# Distribution

Ce document fixe le mode de distribution du SDK mobile.

## Objectif

- distribuer iOS via `Swift Package Manager`
- distribuer Android via Maven Central
- garder un versioning unique et explicite entre les deux plateformes

## iOS

Artifact recommande:
- package Swift expose depuis la racine via [Package.swift](../../Package.swift)
- implementation Swift dans [mobile/ios-sdk](../../mobile/ios-sdk)

Mode de distribution recommande:
- tags Git `vX.Y.Z` (`v0.4.1`), la meme version pour iOS, Android, React Native et Flutter

Dry-run local recommande avant tag distant:
- verifier le package SPM de la racine
- verifier la demo iOS qui consomme ce package racine

```bash
cd ekoo-mobile-sdk
swift test
```

Integration client cible:

```swift
.package(url: "https://github.com/ekoo-co/ekoo-mobile-sdk.git", from: "0.4.1")
```

Points a figer avant publication:
- compatibilite `iOS 16+`
- surface publique `EkooSDK`, `EkooWidgetView`, `EkooWidgetOptions`, `EkooWidgetEvent`
- changelog et notes de migration
- app cliente de demo qui consomme le package publie, pas le chemin local

Validation locale type integrateur:
- resoudre le package depuis la racine du repo
- builder une app cliente ou la demo iOS sans reference a un repo distinct

## CocoaPods (React Native, Flutter)

Les paquets React Native et Flutter dependent du pod `EkooSDK`, de la meme version. Sa spec est a la racine du depot ([EkooSDK.podspec](../../EkooSDK.podspec)) : l'app le prend depuis Git, au tag de la version.

```ruby
pod 'EkooSDK', :git => 'https://github.com/ekoo-co/ekoo-mobile-sdk.git', :tag => 'v0.4.1'
```

Le depot CocoaPods central n'accepte plus de nouvelles versions : pas de `pod trunk push`. A chaque version, la version de `EkooSDK.podspec`, des podspecs des paquets et de `package.json` / `pubspec.yaml` est la meme que le tag.

## Android

Le SDK est publie sur Maven Central, le depot par defaut des projets Android : le client ajoute une ligne, sans jeton ni depot a configurer.

```kotlin
implementation("co.ekoo:sdk:0.4.1")
```

A faire une seule fois (compte Ekoo, pas un compte personnel) :
1. Creer un compte sur [central.sonatype.com](https://central.sonatype.com) et y ajouter le namespace `co.ekoo`.
2. Le verifier : Sonatype donne un code a mettre dans un enregistrement DNS `TXT` de `ekoo.co`.
3. Creer une cle de signature et publier sa partie publique :
   ```bash
   gpg --full-generate-key
   gpg --keyserver keyserver.ubuntu.com --send-keys <ID>
   gpg --armor --export-secret-keys <ID>   # valeur de MAVEN_SIGNING_KEY
   ```
   La cle privee et son mot de passe vont dans le coffre de l'equipe : perdus, il faut une nouvelle cle.
4. Sur Central, generer un "user token", puis ajouter 4 secrets au depot GitHub : `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `MAVEN_SIGNING_KEY`, `MAVEN_SIGNING_PASSWORD`.

A chaque version : pousser le tag `vX.Y.Z`. La CI envoie les fichiers signes sur Central, qui les controle. Il reste a cliquer "Publish" sur [la page des deploiements](https://central.sonatype.com/publishing/deployments) : c'est volontaire, une version publiee ne peut plus etre ni modifiee ni supprimee.

Essai local, sans compte ni cle :

```bash
cd mobile/android-sdk
./gradlew :sdk:publishToMavenLocal
```

Les coordonnees et le POM sont dans `mobile/android-sdk/gradle.properties`.

## Licence

Apache 2.0 pour tous les paquets ([LICENSE](../../LICENSE), [NOTICE](../../NOTICE)).

## Versioning

Regle recommandee:
- meme version fonctionnelle pour iOS et Android tant que les APIs publiques restent alignees

Exemple:
- iOS `0.4.1`
- Android `0.4.1`

Si une seule plateforme diverge temporairement:
- conserver la meme version produit si le contrat integrateur reste equivalent
- sinon publier une version mineure explicite et documenter l'ecart

## Checklist De Release

1. executer les tests du package iOS
2. builder l'app `demo-ios`
3. executer les tests Android
4. builder l'app `demo-android`
5. verifier la doc `quickstart-ios` et `quickstart-android`
6. tagger la version
7. publier iOS et Android
8. refaire un test d'integration depuis une app cliente vierge

## Commandes De Verification

```bash
cd ekoo-mobile-sdk
swift test
```

```bash
xcodebuild -project mobile/demo-ios/EkooDemoIOS.xcodeproj -scheme EkooDemoIOS -configuration Debug -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
```

```bash
cd mobile/android-sdk
./gradlew test --console=plain --stacktrace
```

```bash
cd mobile/demo-android
./gradlew :app:assembleDebug --console=plain --stacktrace
```
