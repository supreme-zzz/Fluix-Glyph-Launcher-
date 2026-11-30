import React, { useState } from 'react';
import { ROADMAP_FEATURES } from '../data/fluixDefaults';
import { RoadmapFeature } from '../types/fluix';

export const RoadmapView: React.FC = () => {
  const [selectedId, setSelectedId] = useState<string>(ROADMAP_FEATURES[0].id);

  const selected: RoadmapFeature =
    ROADMAP_FEATURES.find((f) => f.id === selectedId) || ROADMAP_FEATURES[0];

  return (
    <div className="space-y-6">
      <div className="bg-white border border-neutral-200 rounded-2xl p-6">
        <h2 className="text-lg font-display font-semibold text-neutral-950">
          Section 4 Roadmap Specifications
        </h2>
        <p className="text-sm text-neutral-500 mt-1">
          Every upcoming capability is designed off by default, keeps the home screen strictly minimal, and degrades gracefully down to Android 8.0 (API 26).
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-5 bg-white border border-neutral-200 rounded-2xl divide-y divide-neutral-100 overflow-hidden">
          {ROADMAP_FEATURES.map((item, idx) => {
            const active = item.id === selected.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setSelectedId(item.id)}
                className={`w-full text-left px-5 py-4 transition-colors ${
                  active ? 'bg-neutral-950 text-white' : 'hover:bg-neutral-50 text-neutral-900'
                }`}
              >
                <div className="flex items-baseline justify-between gap-3">
                  <span className="text-sm font-medium">
                    {String(idx + 1).padStart(2, '0')}. {item.title}
                  </span>
                </div>
                <div
                  className={`text-xs mt-1 ${
                    active ? 'text-neutral-400' : 'text-neutral-500'
                  }`}
                >
                  {item.targetFiles.join(' · ')}
                </div>
              </button>
            );
          })}
        </div>

        <div className="lg:col-span-7 bg-white border border-neutral-200 rounded-2xl p-6 space-y-5">
          <div>
            <div className="text-xs text-neutral-500 flex items-center gap-2">
              <span>{selected.status}</span>
              <span aria-hidden="true">·</span>
              <span>{selected.offByDefault ? 'Off by default' : 'Core'}</span>
              <span aria-hidden="true">·</span>
              <span>minSdk 26+</span>
            </div>
            <h3 className="text-xl font-display font-semibold text-neutral-950 mt-1">
              {selected.title}
            </h3>
            <p className="text-sm text-neutral-600 mt-2 leading-relaxed">
              {selected.summary}
            </p>
          </div>

          <div className="p-4 rounded-xl bg-neutral-50 border border-neutral-200/80 space-y-1">
            <span className="text-xs font-medium text-neutral-700 block">
              Android Platform Mechanism
            </span>
            <p className="text-xs font-mono text-neutral-800">{selected.androidApiNote}</p>
          </div>

          <div className="space-y-2">
            <span className="text-xs font-medium text-neutral-700 block">
              Files Modified
            </span>
            <div className="flex flex-wrap gap-2">
              {selected.targetFiles.map((file) => (
                <code
                  key={file}
                  className="px-2.5 py-1 rounded-lg bg-neutral-100 text-xs font-mono text-neutral-800"
                >
                  {file}
                </code>
              ))}
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-neutral-100">
            <span className="text-xs font-medium text-neutral-700 block">
              Architecture Constraints
            </span>
            <ul className="space-y-2 text-sm text-neutral-600 list-disc pl-5">
              {selected.implementationNotes.map((note, idx) => (
                <li key={idx}>{note}</li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </div>
  );
};
