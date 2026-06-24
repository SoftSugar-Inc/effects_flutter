# Contributing

Thank you for your interest in improving the SenseAR Effects Flutter demo.

## How to Contribute

1. Fork the repository and create a feature branch.
2. Keep changes focused and scoped to one issue or feature.
3. Run the relevant Flutter, iOS, or Android checks before opening a pull request.
4. Do not commit private license files, signing material, build outputs, or local IDE state.
5. Open a pull request with a clear description of the behavior change and validation performed.

## Development Checks

For the main demo app:

```bash
cd sense_me_effects_flutter
flutter pub get
flutter analyze
```

For the plugin:

```bash
cd st_mobile_flutter_plugin
flutter pub get
flutter analyze
```

When touching iOS dependencies:

```bash
cd sense_me_effects_flutter/ios
pod install
```

## Licenses and Secrets

Never submit:

- `*.lic`
- keystores or signing certificates
- provisioning profiles
- API tokens or private keys
- generated build output
