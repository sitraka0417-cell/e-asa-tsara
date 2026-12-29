# e-asa Tsara — application Android (ministère pastoral)

- Package : `com.easatsara.app`
- Nom de l'app : `e-asa Tsara`
- Kotlin + Jetpack Compose + Firebase (Authentication e-mail/mot de passe + Cloud Firestore)

## Étapes
1. Console Firebase → créer le projet → ajouter une app Android avec le package `com.easatsara.app`.
2. Télécharger `google-services.json` et le mettre dans le dossier `app/` (ou créer le secret GitHub `GOOGLE_SERVICES_JSON` avec son contenu).
3. Authentication → Sign-in method → activer « E-mail/Mot de passe ».
4. Firestore Database → créer la base → onglet Règles → coller le contenu de `firestore.rules` → Publier.
5. Pousser le projet sur GitHub : le workflow `Build APK e-asa Tsara` produit l'APK dans Actions → Artifacts.
