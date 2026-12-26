from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def test_verified_xt_connection_arms_user_requested_unattended_mode_only_after_permissions():
    source = (ROOT / "app/src/main/java/com/cryptoaipro/monitor/XtCredentialVault.kt").read_text()
    panel = source.split("internal fun XtApiCredentialPanel", 1)[1].split("/**", 1)[0]
    save_flow = panel.split("XtCredentialVault.save(context, appKey, secret)", 1)[1].split(
        "Button(", 1
    )[0]
    assert "accountSnapshot()" in save_flow
    assert "val verified = account.canTrade && account.canOpenPosition" in save_flow
    assert save_flow.index("check(verified)") < save_flow.index(
        "XtLiveTradingEngine.setEnabled(context, true)"
    )
    assert save_flow.index("check(verified)") < save_flow.index(
        "XtLiveTradingEngine.setAutoEnabled(context, true)"
    )
    assert "XtLiveTradingEngine.isAutoEnabled(context)" in save_flow
    assert "startForegroundService(serviceIntent)" in save_flow
    assert "setAutoEnabled(context, false)" in save_flow
    assert "setEnabled(context, false)" in save_flow


def test_auto_mode_keeps_per_order_confirmation_out_of_background_scan():
    engine = (ROOT / "app/src/main/java/com/cryptoaipro/monitor/XtLiveTradingEngine.kt").read_text()
    scan = engine.split("suspend fun processScan", 1)[1]
    assert "XtAutomaticTradingPolicy.mayRun" in scan
    assert "prepareManual(context, candidate)" in scan
    assert "executeManual(context, candidate, preview)" in scan
    assert "last_auto_signal_key" in scan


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
