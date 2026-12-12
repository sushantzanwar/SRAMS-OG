import { defineConfig } from '@playwright/test';
import { existsSync } from 'node:fs';
import { mkdir } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { randomUUID } from 'node:crypto';

const runId = `srams-phase3c1-${new Date().toISOString().replaceAll(':', '-')}-${randomUUID().slice(0, 8)}`;
const testTmpRoot = process.env.SRAMS_TEST_TMP
  ? path.resolve(process.env.SRAMS_TEST_TMP)
  : path.join(tmpdir(), 'srams-test-tmp');
const tempRoot = path.join(testTmpRoot, 'phase3c1', runId);
await mkdir(tempRoot, { recursive: true });
process.env.SRAMS_TEST_TMP = testTmpRoot;
process.env.SRAMS_E2E_DB_PATH = path.join(tempRoot, 'srams-e2e.sqlite');
process.env.SRAMS_AUTO_SCHEMA_BOOTSTRAP = '0';
process.env.DB_MIGRATION_ENABLED = 'false';

const defaultVenvPython =
  process.platform === 'win32'
    ? path.resolve(process.cwd(), 'backend', '.venv', 'Scripts', 'python.exe')
    : path.resolve(process.cwd(), 'backend', '.venv', 'bin', 'python');
const backendPython = process.env.SRAMS_E2E_PYTHON
  ? path.resolve(process.env.SRAMS_E2E_PYTHON)
  : defaultVenvPython;

if (!existsSync(backendPython)) {
  throw new Error(
    `Backend Python executable not found at "${backendPython}". Create backend/.venv or set SRAMS_E2E_PYTHON.`
  );
}

export default defineConfig({
  testDir: './tests/e2e',
  fullyParallel: false,
  workers: 1,
  timeout: 60000,
  expect: { timeout: 10000 },
  reporter: [['list'], ['json', { outputFile: path.join(tempRoot, 'playwright-results.json') }]],
  outputDir: path.join(tempRoot, 'test-results'),
  use: {
    baseURL: 'http://127.0.0.1:5173',
    browserName: 'chromium',
    channel: 'msedge',
    headless: true,
    trace: 'retain-on-failure',
    screenshot: 'off',
    video: 'off',
  },
  webServer: [
    {
      command: `"${backendPython}" "${path.resolve(process.cwd(), 'scripts', 'run_e2e_backend.py')}"`,
      url: 'http://127.0.0.1:5000/api/locations/health',
      reuseExistingServer: false,
      timeout: 60000,
      env: {
        SRAMS_TEST_TMP: process.env.SRAMS_TEST_TMP,
        SRAMS_E2E_DB_PATH: process.env.SRAMS_E2E_DB_PATH,
        SRAMS_AUTO_SCHEMA_BOOTSTRAP: '0',
        DB_MIGRATION_ENABLED: 'false',
      },
    },
    {
      command: 'npm run dev -- --host 127.0.0.1',
      url: 'http://127.0.0.1:5173',
      reuseExistingServer: false,
      timeout: 60000,
      env: { SRAMS_AUTO_SCHEMA_BOOTSTRAP: '0', DB_MIGRATION_ENABLED: 'false' },
    },
  ],
});
