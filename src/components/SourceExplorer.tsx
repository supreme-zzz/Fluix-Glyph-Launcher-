import React, { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderTree, Search } from 'lucide-react';
import { ANDROID_REPO_FILES } from '../data/androidRepo';
import { RepoFile } from '../types/fluix';

interface SourceExplorerProps {
  onDownloadZip: () => void;
  downloading: boolean;
}

type CategoryFilter = 'all' | RepoFile['category'];

export const SourceExplorer: React.FC<SourceExplorerProps> = ({
  onDownloadZip,
  downloading,
}) => {
  const [selectedPath, setSelectedPath] = useState<string>(
    'app/src/main/java/com/fluix/launcher/HomeActivity.kt'
  );
  const [filter, setFilter] = useState<CategoryFilter>('all');
  const [search, setSearch] = useState('');
  const [copiedPath, setCopiedPath] = useState<string | null>(null);

  const filteredFiles = useMemo(() => {
    return ANDROID_REPO_FILES.filter((f) => {
      if (filter !== 'all' && f.category !== filter) return false;
      if (search.trim()) {
        const q = search.trim().toLowerCase();
        return (
          f.path.toLowerCase().includes(q) ||
          f.summary.toLowerCase().includes(q)
        );
      }
      return true;
    });
  }, [filter, search]);

  const activeFile = useMemo(
    () =>
      ANDROID_REPO_FILES.find((f) => f.path === selectedPath) ||
      filteredFiles[0] ||
      ANDROID_REPO_FILES[0],
    [selectedPath, filteredFiles]
  );

  const handleCopy = (file: RepoFile) => {
    navigator.clipboard?.writeText(file.content);
    setCopiedPath(file.path);
    setTimeout(() => setCopiedPath(null), 1800);
  };

  const lines = useMemo(() => activeFile.content.split('\n'), [activeFile]);

  return (
    <div className="space-y-6">
      {/* Top Toolbar */}
      <div className="bg-white border border-neutral-200 rounded-2xl p-5 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-display font-semibold text-neutral-950">
            Android Kotlin & Compose Source Tree
          </h2>
          <p className="text-sm text-neutral-500">
            Complete v1.2 repository matching AGP 8.5.2 · Kotlin 2.0.20 · Compose BOM 2024.09.00 · minSdk 26 / targetSdk 34
          </p>
        </div>
        <button
          type="button"
          onClick={onDownloadZip}
          disabled={downloading}
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          {downloading ? 'Packaging ZIP...' : 'Download GitHub Repo (.zip)'}
        </button>
      </div>

      {/* Main Split Workspace */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* File Tree Sidebar */}
        <div className="lg:col-span-4 bg-white border border-neutral-200 rounded-2xl overflow-hidden">
          <div className="p-3.5 border-b border-neutral-100 space-y-2.5">
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-neutral-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Filter files..."
                className="w-full pl-8 pr-3 py-1.5 rounded-lg bg-neutral-50 border border-neutral-200 text-xs text-neutral-900 focus:outline-none focus:border-neutral-400"
              />
            </div>

            <div className="flex flex-wrap gap-1">
              {(
                [
                  { id: 'all', label: 'All' },
                  { id: 'kotlin', label: 'Kotlin' },
                  { id: 'manifest_res', label: 'XML & Res' },
                  { id: 'ci', label: 'CI' },
                  { id: 'root', label: 'Gradle' },
                  { id: 'web', label: 'Web OTA' },
                ] as { id: CategoryFilter; label: string }[]
              ).map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setFilter(tab.id)}
                  className={`px-2.5 py-1 rounded-md text-[11px] font-medium transition-colors whitespace-nowrap ${
                    filter === tab.id
                      ? 'bg-neutral-950 text-white'
                      : 'bg-neutral-100 text-neutral-600 hover:text-neutral-900'
                  }`}
                >
                  {tab.label}
                </button>
              ))}
            </div>
          </div>

          <div className="max-h-[540px] overflow-y-auto divide-y divide-neutral-100">
            {filteredFiles.map((file) => {
              const active = file.path === activeFile.path;
              const shortName = file.path.split('/').pop() || file.path;
              const dirName = file.path.includes('/')
                ? file.path.slice(0, file.path.lastIndexOf('/'))
                : 'root';
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-4 py-3 flex items-start gap-2.5 transition-colors ${
                    active ? 'bg-neutral-950 text-white' : 'hover:bg-neutral-50 text-neutral-900'
                  }`}
                >
                  <FileCode2
                    className={`w-4 h-4 mt-0.5 shrink-0 ${
                      active ? 'text-white' : 'text-neutral-400'
                    }`}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="text-xs font-mono font-medium truncate">{shortName}</div>
                    <div
                      className={`text-[11px] truncate ${
                        active ? 'text-neutral-400' : 'text-neutral-500'
                      }`}
                    >
                      {dirName}
                    </div>
                  </div>
                </button>
              );
            })}
            {filteredFiles.length === 0 && (
              <div className="p-6 text-center text-xs text-neutral-500">
                No repository files match "{search}".
              </div>
            )}
          </div>
        </div>

        {/* Code Viewer */}
        <div className="lg:col-span-8 bg-neutral-950 border border-neutral-800 rounded-2xl overflow-hidden text-neutral-100">
          <div className="px-5 py-3.5 border-b border-neutral-800 flex flex-wrap items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-xs font-mono text-white truncate">
                <FolderTree className="w-3.5 h-3.5 text-neutral-400 shrink-0" />
                <span className="truncate">{activeFile.path}</span>
              </div>
              <p className="text-[11px] text-neutral-400 mt-0.5">{activeFile.summary}</p>
            </div>
            <button
              type="button"
              onClick={() => handleCopy(activeFile)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-neutral-900 border border-neutral-700 text-xs font-medium text-white hover:bg-neutral-800 transition-colors whitespace-nowrap shrink-0"
            >
              {copiedPath === activeFile.path ? (
                <>
                  <Check className="w-3.5 h-3.5 text-emerald-400" />
                  Copied
                </>
              ) : (
                <>
                  <Copy className="w-3.5 h-3.5" />
                  Copy File
                </>
              )}
            </button>
          </div>

          <div className="max-h-[540px] overflow-auto p-4 font-mono text-[12px] leading-relaxed">
            <table className="w-full border-collapse">
              <tbody>
                {lines.map((line, i) => (
                  <tr key={i} className="hover:bg-white/[0.03]">
                    <td className="pr-4 select-none text-right text-neutral-600 tabular-nums w-10 align-top">
                      {i + 1}
                    </td>
                    <td className="whitespace-pre text-neutral-200">{line || ' '}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {/* CI Compilation Caveats & Error Reporting Guide (Section 7) */}
      <div className="bg-white border border-neutral-200 rounded-2xl p-6 grid grid-cols-1 md:grid-cols-2 gap-6">
        <div className="space-y-2">
          <h3 className="text-sm font-display font-semibold text-neutral-950">
            CI Compilation Notes
          </h3>
          <p className="text-xs text-neutral-600 leading-relaxed">
            Because this code is verified in GitHub Actions rather than a local Android Studio install, keep an eye on two areas on first build: ProGuard/R8 rules for release builds (Compose & Biometric reflection) and <code className="font-mono text-neutral-900">gradle/actions/setup-gradle</code> Gradle 8.9 caching. Notice we used <code className="font-mono text-neutral-900">org.json</code> (built into Android SDK) and the Kotlin 2.0.20 Compose compiler plugin to eliminate extra KSP/serialization mismatches.
          </p>
        </div>
        <div className="space-y-2">
          <h3 className="text-sm font-display font-semibold text-neutral-950">
            How to Report a GitHub Actions Build Error
          </h3>
          <p className="text-xs text-neutral-600 leading-relaxed">
            In GitHub → Actions → failed <span className="font-medium text-neutral-900">Build & Release</span> run → open the <span className="font-medium text-neutral-900">Build APK</span> step and paste the lines starting from <code className="font-mono text-neutral-900">e: file:///...</code> or <code className="font-mono text-neutral-900">&gt; Task :app:... FAILED</code>. With those exact lines, any file can be patched cleanly and returned in full.
          </p>
        </div>
      </div>
    </div>
  );
};
