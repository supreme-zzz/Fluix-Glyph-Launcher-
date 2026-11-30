/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useState } from 'react';
import JSZip from 'jszip';
import { Download } from 'lucide-react';
import { ANDROID_REPO_FILES } from './data/androidRepo';
import { DEFAULT_PREFS, INITIAL_APPS } from './data/fluixDefaults';
import { FluixPrefs, TimeBucket, WallpaperId } from './types/fluix';
import { FluixAppIcon } from './components/FourPointStar';
import { PhoneSimulator } from './components/PhoneSimulator';
import { SourceExplorer } from './components/SourceExplorer';
import { PipelineView } from './components/PipelineView';
import { RoadmapView } from './components/RoadmapView';

type NavTab = 'simulator' | 'source' | 'pipeline' | 'roadmap';

export default function App() {
  const [activeTab, setActiveTab] = useState<NavTab>('simulator');
  const [prefs, setPrefs] = useState<FluixPrefs>(DEFAULT_PREFS);
  const [wallpaper, setWallpaper] = useState<WallpaperId>('alpine');
  const [timeBucket, setTimeBucket] = useState<TimeBucket>('morning');
  const [downloading, setDownloading] = useState(false);

  const handleDownloadZip = async () => {
    setDownloading(true);
    try {
      const zip = new JSZip();
      for (const file of ANDROID_REPO_FILES) {
        zip.file(file.path, file.content);
      }
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'fluix-launcher-v1.2.zip';
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="min-h-screen bg-neutral-50 text-neutral-950 flex flex-col">
      {/* Three-Zone Top Bar */}
      <header className="sticky top-0 z-30 bg-white/90 backdrop-blur-md border-b border-neutral-200">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Single-line Brand */}
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('simulator');
            }}
            className="flex items-center gap-2.5 whitespace-nowrap shrink-0"
          >
            <FluixAppIcon size="sm" />
            <span className="text-lg font-display font-bold tracking-tight text-neutral-950">
              Fluix
            </span>
          </a>

          {/* Zone 2: Concise single-line nav links */}
          <nav className="flex items-center gap-5 sm:gap-7 overflow-x-auto no-scrollbar">
            {(
              [
                { id: 'simulator', label: 'Simulator' },
                { id: 'source', label: 'Android Source' },
                { id: 'pipeline', label: 'Release Pipeline' },
                { id: 'roadmap', label: 'Roadmap' },
              ] as { id: NavTab; label: string }[]
            ).map((item) => {
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveTab(item.id)}
                  className={`py-1 text-sm font-medium whitespace-nowrap shrink-0 border-b-2 transition-colors ${
                    active
                      ? 'border-neutral-950 text-neutral-950'
                      : 'border-transparent text-neutral-500 hover:text-neutral-900'
                  }`}
                >
                  {item.label}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: Single Primary Action */}
          <div className="shrink-0 hidden sm:block">
            <button
              type="button"
              onClick={handleDownloadZip}
              disabled={downloading}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-3.5 h-3.5" />
              {downloading ? 'Packaging...' : 'Download Repo'}
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-8">
        {activeTab === 'simulator' && (
          <PhoneSimulator
            prefs={prefs}
            setPrefs={setPrefs}
            apps={INITIAL_APPS}
            wallpaper={wallpaper}
            setWallpaper={setWallpaper}
            timeBucket={timeBucket}
            setTimeBucket={setTimeBucket}
          />
        )}

        {activeTab === 'source' && (
          <SourceExplorer onDownloadZip={handleDownloadZip} downloading={downloading} />
        )}

        {activeTab === 'pipeline' && (
          <PipelineView onDownloadZip={handleDownloadZip} downloading={downloading} />
        )}

        {activeTab === 'roadmap' && <RoadmapView />}
      </main>
    </div>
  );
}
