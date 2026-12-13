import assert from 'node:assert/strict';
import test from 'node:test';
import { compatible, parseBadging } from '../cli.mjs';

const manifest = "package: name='ru.rutube.app' versionCode='312200002' versionName='31.22.0-rustore'";
const verified = {
    ...parseBadging(manifest),
    sha256: '4139bedfb724f067a6d1e5a9ee5f2da7a04926b386534deed32367465af8af2a',
    certificates: ['e907019f373b17cb2efc3525d738d636a99347ee3e0bc683dfba466cad1841d9'],
};

test('manifest parser preserves ABI and config split identity', () => {
    const data = parseBadging(manifest + " split='config.arm64_v8a'\r\nnative-code: 'arm64-v8a'");
    assert.equal(data.split, 'config.arm64_v8a');
    assert.deepEqual(data.abis, ['arm64-v8a']);
    assert.throws(() => parseBadging("package: name='ru.rutube.app'"), /lacks/);
});

test('patch requires the exact package, version, digest and one trusted signer', () => {
    assert.equal(compatible(verified), true);
    for (const change of [{ package: 'rtb.mobile.android' }, { version: '31.22.0-google' },
        { code: '312200003' }, { sha256: '0' }, { certificates: ['0'] },
        { certificates: [...verified.certificates, '0'] }, { split: 'config.arm64_v8a' }]) {
        assert.equal(compatible({ ...verified, ...change }), false);
    }
});
