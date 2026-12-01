# Release signing

`release-cert-sha256.txt` is the **public** SHA-256 fingerprint of the certificate that signs
every GitHub Release APK. The release workflow refuses to publish an APK signed with any other
certificate, and you can check a downloaded APK yourself:

```bash
apksigner verify --print-certs aa-server-control.apk | grep 'SHA-256'
```

The private key is **not** in this repository. It is held by the maintainer outside the repo and
provided to the release workflow only through GitHub Actions secrets
(`AA_RELEASE_KEYSTORE_B64`, `AA_RELEASE_KEYSTORE_PASSWORD`, `AA_RELEASE_KEY_ALIAS`,
`AA_RELEASE_KEY_PASSWORD`). Pull-request and branch builds never see these secrets.
