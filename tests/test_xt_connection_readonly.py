from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def test_saving_xt_credentials_never_arms_live_or_starts_trading_service():
    source = (ROOT / "app/src/main/java/com/cryptoaipro/monitor/XtCredentialVault.kt").read_text()
    panel = source.split("internal fun XtApiCredentialPanel", 1)[1].split("/**", 1)[0]
    save_flow = panel.split("XtCredentialVault.save(context, appKey, secret)", 1)[1].split(
        "Button(", 1
    )[0]
    assert "accountSnapshot()" in save_flow
    assert "markConnectionVerified" in save_flow
    assert "XtLiveTradingEngine.setEnabled(context, true)" not in save_flow
    assert "XtLiveTradingEngine.setAutoEnabled(context, true)" not in save_flow
    assert "startForegroundService" not in save_flow
    assert "startService" not in save_flow


def test_xt_private_connection_uses_keystore_and_documented_futures_host():
    vault = (ROOT / "app/src/main/java/com/cryptoaipro/monitor/XtCredentialVault.kt").read_text()
    client = (ROOT / "app/src/main/java/com/cryptoaipro/monitor/XtAuthenticatedFuturesClient.kt").read_text()
    manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
    assert 'KeyStore.getInstance("AndroidKeyStore")' in vault
    assert 'KeyProperties.BLOCK_MODE_GCM' in vault
    assert 'private val baseUrl = "https://fapi.xt.com"' in client
    assert '"/future/user/v1/account/info"' in client
    assert 'android.permission.INTERNET' in manifest
    assert 'android:usesCleartextTraffic="false"' in manifest
