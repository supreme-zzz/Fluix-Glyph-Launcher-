import React, { useState } from 'react';
import { Check, Copy, Download, Terminal } from 'lucide-react';
import { ANDROID_REPO_FILES } from '../data/androidRepo';

interface PipelineViewProps {
  onDownloadZip: () => void;
  downloading: boolean;
}

export const PipelineView: React.FC<PipelineViewProps> = ({
  onDownloadZip,
  downloading,
}) => {
  const [copiedId, setCopiedId] = useState<string | null>(null);
  const [repoSlug, setRepoSlug] = useState('username/fluix-launcher');

  const releaseYml =
    ANDROID_REPO_FILES.find((f) => f.path === '.github/workflows/release.yml')?.content || '';

  const copyText = (id: string, text: string) => {
    navigator.clipboard?.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 1600);
  };

  const keytoolCmd = `keytool -genkey -v -keystore fluix.jks -keyalg RSA -keysize 2048 -validity 10000 -alias fluix`;
  const base64Cmd = `base64 -w 0 fluix.jks`;

  const sampleVersionJson = JSON.stringify(
    {
      sha: 'a8f3c19d4e21b0f712c9a6301b9d771c8044e112',
      build: '42',
      repo: repoSlug,
      built_at: '2026-11-30T08:41:00Z',
    },
    null,
    2
  );

  return (
    <div className="space-y-6">
      <div className="bg-white border border-neutral-200 rounded-2xl p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-display font-semibold text-neutral-950">
            GitHub Actions Pipeline & One-Time Setup
          </h2>
          <p className="text-sm text-neutral-500">
            Automated APK signing, OTA web bundle packaging, and rolling <code className="font-mono text-neutral-800">latest</code> release.
          </p>
        </div>
        <button
          type="button"
          onClick={onDownloadZip}
          disabled={downloading}
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          {downloading ? 'Packaging ZIP...' : 'Download Repo with .github/'}
        </button>
      </div>

      {/* Missing Workflow & APK Download Fix */}
      <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h3 className="text-base font-display font-semibold text-neutral-950">
              No workflow showing in GitHub Actions?
            </h3>
            <p className="text-xs text-neutral-500 mt-0.5">
              OS file pickers often hide <code className="font-mono text-neutral-800">.github</code> when dragging files into GitHub.
            </p>
          </div>
          <button
            type="button"
            onClick={() => copyText('yml', releaseYml)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 transition-colors whitespace-nowrap shrink-0"
          >
            {copiedId === 'yml' ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            {copiedId === 'yml' ? 'Copied release.yml' : 'Copy release.yml'}
          </button>
        </div>

        <ol className="text-xs text-neutral-600 space-y-1.5 list-decimal pl-5">
          <li>
            In your GitHub repo on branch <code className="font-mono text-neutral-900">main</code>, click <strong className="text-neutral-900">Add file → Create new file</strong>.
          </li>
          <li>
            Type <code className="font-mono text-neutral-900">.github/workflows/release.yml</code> as the path (GitHub creates the hidden folders automatically) and paste the copied workflow.
          </li>
          <li>
            Commit to <code className="font-mono text-neutral-900">main</code>. Open the <strong className="text-neutral-900">Actions</strong> tab and wait for <strong className="text-neutral-900">Build &amp; Release</strong> to turn green.
          </li>
          <li>
            Download <code className="font-mono text-neutral-900">Fluix.apk</code> from your repo&apos;s <strong className="text-neutral-900">Releases → latest</strong> page.
          </li>
        </ol>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* One-Time Keystore & Secrets Setup */}
        <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-5">
          <h3 className="text-base font-display font-semibold text-neutral-950">
            01. One-Time Signing Setup
          </h3>
          <p className="text-xs text-neutral-600 leading-relaxed">
            Signing with a persistent release keystore ensures over-the-air APK updates install cleanly over older versions. Never commit <code className="font-mono text-neutral-900">fluix.jks</code> to GitHub.
          </p>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-neutral-700">Generate keystore</span>
              <button
                type="button"
                onClick={() => copyText('keytool', keytoolCmd)}
                className="inline-flex items-center gap-1 text-xs text-neutral-600 hover:text-neutral-950"
              >
                {copiedId === 'keytool' ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                Copy
              </button>
            </div>
            <pre className="p-3 rounded-xl bg-neutral-950 text-neutral-100 font-mono text-[11px] overflow-x-auto">
              {keytoolCmd}
            </pre>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-neutral-700">Encode to base64</span>
              <button
                type="button"
                onClick={() => copyText('b64', base64Cmd)}
                className="inline-flex items-center gap-1 text-xs text-neutral-600 hover:text-neutral-950"
              >
                {copiedId === 'b64' ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                Copy
              </button>
            </div>
            <pre className="p-3 rounded-xl bg-neutral-950 text-neutral-100 font-mono text-[11px] overflow-x-auto">
              {base64Cmd}
            </pre>
          </div>

          <div className="pt-2 border-t border-neutral-100 space-y-2">
            <span className="text-xs font-medium text-neutral-700 block">
              Required GitHub Repository Secrets
            </span>
            <div className="grid grid-cols-2 gap-2 text-xs font-mono">
              {['KEYSTORE_BASE64', 'KS_PASS', 'KEY_ALIAS', 'KEY_PASS'].map((secret) => (
                <div
                  key={secret}
                  className="px-3 py-2 rounded-lg bg-neutral-50 border border-neutral-200 text-neutral-800"
                >
                  {secret}
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Rolling Release & OTA Anatomy */}
        <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-5">
          <h3 className="text-base font-display font-semibold text-neutral-950">
            02. Rolling "latest" Release & OTA Split
          </h3>

          <div className="space-y-2">
            <label className="text-xs font-medium text-neutral-700 block">
              Preview Repo Slug
            </label>
            <input
              type="text"
              value={repoSlug}
              onChange={(e) => setRepoSlug(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-neutral-200 text-xs font-mono text-neutral-900 focus:outline-none focus:border-neutral-400"
            />
          </div>

          <div className="space-y-2 text-xs text-neutral-600">
            <div className="flex items-start gap-2.5 p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <Terminal className="w-4 h-4 text-neutral-700 shrink-0 mt-0.5" />
              <div>
                <p className="font-medium text-neutral-900">1. fluix-web-bundle.zip</p>
                <p className="mt-0.5">
                  Unpacked safely (zip-slip checked) to <code className="font-mono">filesDir/web_ota</code> when <code className="font-mono">sha</code> changes. Web updates apply immediately without reinstalling the APK.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-2.5 p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <Terminal className="w-4 h-4 text-neutral-700 shrink-0 mt-0.5" />
              <div>
                <p className="font-medium text-neutral-900">2. Fluix.apk</p>
                <p className="mt-0.5">
                  Built with <code className="font-mono">BuildConfig.COMMIT_SHA</code>, <code className="font-mono">REPO</code>, and <code className="font-mono">BUILD</code>. Updater offers "Download new APK" when native code changes.
                </p>
              </div>
            </div>
          </div>

          <div className="space-y-1.5">
            <span className="text-xs font-medium text-neutral-700 block">
              Generated <code className="font-mono">dist/version.json</code>
            </span>
            <pre className="p-3.5 rounded-xl bg-neutral-950 text-neutral-100 font-mono text-[11px] overflow-x-auto">
              {sampleVersionJson}
            </pre>
            <p className="text-[11px] font-mono text-neutral-500 break-all">
              https://github.com/{repoSlug}/releases/download/latest/version.json
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};
