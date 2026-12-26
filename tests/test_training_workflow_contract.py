from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def test_neural_refresh_targets_tenaxis_branch_for_every_trigger():
    workflow = (ROOT / ".github/workflows/wolf-deep-learning.yml").read_text()
    assert "- wolfblack-unified-brain-gen1" in workflow
    assert "ref: wolfblack-unified-brain-gen1" in workflow
    assert 'git fetch origin "wolfblack-unified-brain-gen1"' in workflow
    assert 'git push origin "HEAD:wolfblack-unified-brain-gen1"' in workflow
    assert "GITHUB_REF_NAME" not in workflow


def test_training_workflow_manifest_contract_matches_trainer():
    workflow = (ROOT / ".github/workflows/wolf-deep-learning.yml").read_text()
    trainer = (ROOT / "tools/train_wolf_ensemble.py").read_text()
    required = (
        'data_source_policy"]=="XT_USDT_M_CRYPTO_ONLY"',
        'asset_class_policy"]=="XT_SPOT_CRYPTO_AND_COINGECKO_IDENTITY_MATCH"',
        'crypto_only_verified"] is True',
        'crypto_asset_registry_source"]=="COINGECKO_PUBLIC_COINS_LIST"',
        'asset_classification',
    )
    for contract in required:
        assert contract in workflow
    for contract in required[:4]:
        assert contract in trainer
    assert 'asset_map.get(symbol, {}).get("asset_class") != "crypto"' in trainer
    assert 'asset_map.get(symbol, {}).get("asset_class")=="crypto"' in workflow
