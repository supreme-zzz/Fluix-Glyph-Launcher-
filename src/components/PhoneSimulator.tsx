import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Bluetooth,
  Check,
  ChevronRight,
  Copy,
  Download,
  ExternalLink,
  Fingerprint,
  Globe,
  Lock,
  MoreHorizontal,
  RefreshCw,
  Search,
  Shield,
  Sliders,
  Smartphone,
  Sun,
  Unlock,
  Volume2,
  Wifi,
  X,
} from 'lucide-react';
import {
  AndroidAppItem,
  AnimationStyle,
  FluixPrefs,
  GestureAction,
  IconShape,
  PinnedShortcut,
  TimeBucket,
  WallpaperId,
} from '../types/fluix';
import { hslToHex, TIME_BUCKETS, WALLPAPERS } from '../data/fluixDefaults';
import { FluixAppIcon, FourPointStar } from './FourPointStar';

interface PhoneSimulatorProps {
  prefs: FluixPrefs;
  setPrefs: React.Dispatch<React.SetStateAction<FluixPrefs>>;
  apps: AndroidAppItem[];
  wallpaper: WallpaperId;
  setWallpaper: (w: WallpaperId) => void;
  timeBucket: TimeBucket;
  setTimeBucket: (b: TimeBucket) => void;
}

type DeviceScreen = 'home' | 'settings_welcome' | 'settings_loading' | 'settings' | 'web_activity';

export const PhoneSimulator: React.FC<PhoneSimulatorProps> = ({
  prefs,
  setPrefs,
  apps,
  wallpaper,
  setWallpaper,
  timeBucket,
  setTimeBucket,
}) => {
  const [screen, setScreen] = useState<DeviceScreen>('home');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [quickSettingsOpen, setQuickSettingsOpen] = useState(false);
  const [quickToggles, setQuickToggles] = useState({ wifi: true, bluetooth: false });
  const [privateUnlocked, setPrivateUnlocked] = useState(false);
  const [biometricOpen, setBiometricOpen] = useState(false);
  const [pinInput, setPinInput] = useState('');
  const [pinError, setPinError] = useState('');
  const [lockedOverlay, setLockedOverlay] = useState(false);
  const [notifShadeOpen, setNotifShadeOpen] = useState(false);
  const [launchToast, setLaunchToast] = useState<string | null>(null);
  const [pendingPinRequest, setPendingPinRequest] = useState<PinnedShortcut | null>(null);
  const [backupRestoreOpen, setBackupRestoreOpen] = useState(false);
  const [restoreText, setRestoreText] = useState('');
  const [updateStatus, setUpdateStatus] = useState<'idle' | 'checking' | 'uptodate' | 'available'>('idle');
  const [contextApp, setContextApp] = useState<AndroidAppItem | null>(null);

  // Gesture drag tracking
  const dragStartY = useRef<number | null>(null);
  const lastTapRef = useRef<number>(0);

  const accentHex = useMemo(
    () => hslToHex(prefs.accentHue, prefs.accentSaturation, 60),
    [prefs.accentHue, prefs.accentSaturation]
  );

  // Calculate CSS transition duration & easing from Look & Motion prefs
  const motionSpec = useMemo(() => {
    if (prefs.lightweightMode || prefs.animStyle === 'sharp') {
      return { durationMs: 130, easing: 'cubic-bezier(0.2, 0, 0, 1)' };
    }
    const baseMs =
      prefs.animStyle === 'soft' ? 380 : prefs.animStyle === 'bounce' ? 420 : 280;
    const durationMs = Math.round(baseMs * prefs.animIntensity);
    const easing =
      prefs.animStyle === 'bounce'
        ? 'cubic-bezier(0.34, 1.38, 0.64, 1)'
        : prefs.animStyle === 'soft'
        ? 'cubic-bezier(0.22, 1, 0.36, 1)'
        : 'cubic-bezier(0.16, 1, 0.3, 1)';
    return { durationMs, easing };
  }, [prefs.animIntensity, prefs.animStyle, prefs.lightweightMode]);

  // Relock private apps whenever drawer closes
  useEffect(() => {
    if (!drawerOpen) {
      setPrivateUnlocked(false);
      setContextApp(null);
    }
  }, [drawerOpen]);

  // Auto-advance settings loading screen
  useEffect(() => {
    if (screen !== 'settings_loading') return;
    const t = setTimeout(() => setScreen('settings'), 900);
    return () => clearTimeout(t);
  }, [screen]);

  // Toast timeout
  useEffect(() => {
    if (!launchToast) return;
    const t = setTimeout(() => setLaunchToast(null), 2200);
    return () => clearTimeout(t);
  }, [launchToast]);

  const shapeClass =
    prefs.iconShape === 'circle'
      ? 'rounded-full'
      : prefs.iconShape === 'squircle'
      ? 'rounded-[13px]'
      : 'rounded-[5px]';

  const nonPrivateApps = useMemo(() => {
    const priv = new Set(prefs.privatePackages);
    return apps
      .filter((a) => !priv.has(a.packageName))
      .sort((a, b) => a.label.localeCompare(b.label));
  }, [apps, prefs.privatePackages]);

  const privateApps = useMemo(() => {
    const priv = new Set(prefs.privatePackages);
    return apps
      .filter((a) => priv.has(a.packageName))
      .sort((a, b) => a.label.localeCompare(b.label));
  }, [apps, prefs.privatePackages]);

  const filteredPublicApps = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return nonPrivateApps;
    return nonPrivateApps.filter((a) => a.label.toLowerCase().includes(q));
  }, [nonPrivateApps, query]);

  const filteredPrivateApps = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return privateApps;
    return privateApps.filter((a) => a.label.toLowerCase().includes(q));
  }, [privateApps, query]);

  const smartSuggestions = useMemo(() => {
    const bucketUsage = prefs.usageCounts[timeBucket] || {};
    const priv = new Set(prefs.privatePackages);
    return [...apps]
      .filter((a) => !priv.has(a.packageName))
      .sort((a, b) => (bucketUsage[b.packageName] || 0) - (bucketUsage[a.packageName] || 0))
      .slice(0, 4);
  }, [apps, prefs.privatePackages, prefs.usageCounts, timeBucket]);

  const runGesture = (action: GestureAction) => {
    if (!prefs.gesturesEnabled) return;
    if (action === 'drawer') {
      setDrawerOpen(true);
    } else if (action === 'notifications') {
      if (!prefs.accessibilityEnabled) {
        setLaunchToast('Enable "Fluix gestures" accessibility service in settings');
        return;
      }
      setNotifShadeOpen(true);
    } else if (action === 'lock') {
      if (!prefs.accessibilityEnabled) {
        setLaunchToast('Enable "Fluix gestures" accessibility service in settings');
        return;
      }
      setLockedOverlay(true);
      setDrawerOpen(false);
    } else if (action === 'quick_settings') {
      setQuickSettingsOpen(true);
    }
  };

  const launchApp = (app: AndroidAppItem) => {
    if (app.packageName === 'com.fluix.launcher') {
      setDrawerOpen(false);
      setQuery('');
      setScreen('settings');
      return;
    }
    setPrefs((prev) => {
      const bucketMap = { ...(prev.usageCounts[timeBucket] || {}) };
      bucketMap[app.packageName] = (bucketMap[app.packageName] || 0) + 1;
      return {
        ...prev,
        usageCounts: {
          ...prev.usageCounts,
          [timeBucket]: bucketMap,
        },
      };
    });
    setLaunchToast(`Launched ${app.label}`);
  };

  const togglePrivatePackage = (pkg: string) => {
    setPrefs((prev) => {
      const exists = prev.privatePackages.includes(pkg);
      return {
        ...prev,
        privatePackages: exists
          ? prev.privatePackages.filter((p) => p !== pkg)
          : [...prev.privatePackages, pkg],
      };
    });
    setContextApp(null);
  };

  const simulateExternalPinRequest = (app: AndroidAppItem) => {
    if (!prefs.isDefaultLauncher) {
      setLaunchToast('Fluix must be default Home app for PinActivity');
      return;
    }
    setPendingPinRequest({
      id: `${app.packageName}\u0001custom_${Date.now()}`,
      packageName: app.packageName,
      shortcutId: `icon_override_${app.label.toLowerCase()}`,
      label: app.label,
      iconKey: app.monogram,
      customTint: accentHex,
    });
  };

  const acceptPinRequest = () => {
    if (!pendingPinRequest) return;
    setPrefs((prev) => ({
      ...prev,
      pinnedShortcuts: [...prev.pinnedShortcuts.slice(-3), pendingPinRequest],
    }));
    setPendingPinRequest(null);
    setLaunchToast('Pinned shortcut saved to home screen');
  };

  const removePin = (id: string) => {
    setPrefs((prev) => ({
      ...prev,
      pinnedShortcuts: prev.pinnedShortcuts.filter((p) => p.id !== id),
    }));
    setLaunchToast('Shortcut removed');
  };

  const handleCanvasPointerDown = (e: React.PointerEvent) => {
    dragStartY.current = e.clientY;
  };

  const handleCanvasPointerUp = (e: React.PointerEvent) => {
    if (dragStartY.current === null) return;
    const dy = e.clientY - dragStartY.current;
    dragStartY.current = null;

    if (dy < -48) {
      if (!drawerOpen) runGesture(prefs.swipeUp);
      return;
    }
    if (dy > 48) {
      if (drawerOpen) {
        setDrawerOpen(false);
        setQuery('');
      } else {
        runGesture(prefs.swipeDown);
      }
      return;
    }

    // Check double tap on empty home area
    const target = e.target as HTMLElement;
    if (target.dataset.homeCanvas === 'true' && !drawerOpen) {
      const now = Date.now();
      if (now - lastTapRef.current < 320) {
        runGesture(prefs.doubleTap);
        lastTapRef.current = 0;
      } else {
        lastTapRef.current = now;
      }
    }
  };

  const handlePinSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (pinInput === '1234') {
      setPrivateUnlocked(true);
      setBiometricOpen(false);
      setPinInput('');
      setPinError('');
    } else {
      setPinError('Try PIN 1234 or tap Biometric');
    }
  };

  const wp = WALLPAPERS[wallpaper];

  return (
    <div className="flex flex-col lg:flex-row gap-6 items-start">
      {/* Left/Center: Interactive Android Phone Canvas */}
      <div className="w-full lg:w-auto flex flex-col items-center shrink-0">
        {/* Android Device Frame */}
        <div className="relative w-[340px] h-[690px] rounded-[42px] bg-neutral-950 p-[10px] border border-neutral-800 shadow-2xl select-none">
          {/* Speaker / Camera Cutout */}
          <div className="absolute top-[18px] left-1/2 -translate-x-1/2 w-3.5 h-3.5 rounded-full bg-black border border-neutral-800 z-40" />

          {/* Screen Viewport */}
          <div className="relative w-full h-full rounded-[32px] overflow-hidden bg-black text-white flex flex-col">
            {/* Status Bar */}
            <div className="relative z-30 flex items-center justify-between px-6 pt-3 pb-1.5 text-[11px] font-medium text-white/90 tabular-nums pointer-events-none">
              <span>00:41</span>
              <div className="flex items-center gap-2 text-[10px] text-white/80">
                <span>5G</span>
                <span>94%</span>
              </div>
            </div>

            {/* SCREEN: HOME LAUNCHER (HomeActivity.kt) */}
            {screen === 'home' && (
              <div
                data-home-canvas="true"
                onPointerDown={handleCanvasPointerDown}
                onPointerUp={handleCanvasPointerUp}
                className={`relative flex-1 flex flex-col overflow-hidden ${wp.bgClass}`}
              >
                {/* Untouched Wallpaper Layer */}
                {wp.src && (
                  <img
                    src={wp.src}
                    alt={wp.label}
                    referrerPolicy="no-referrer"
                    draggable={false}
                    className="absolute inset-0 w-full h-full object-cover pointer-events-none"
                  />
                )}

                {/* Android 12+ Window Background Blur + Drawer Backdrop driven by one progress */}
                <div
                  className="absolute inset-0 pointer-events-none"
                  style={{
                    opacity: drawerOpen ? 1 : 0,
                    backdropFilter: drawerOpen ? `blur(${prefs.drawerBlur}px)` : 'blur(0px)',
                    WebkitBackdropFilter: drawerOpen ? `blur(${prefs.drawerBlur}px)` : 'blur(0px)',
                    backgroundColor: `rgba(8, 8, 10, ${drawerOpen ? prefs.drawerAlpha : 0})`,
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, backdrop-filter ${motionSpec.durationMs}ms ${motionSpec.easing}, background-color ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                />

                {/* Top Search Bar (Home screen's sole primary anchor) */}
                <div className="relative z-20 px-4 pt-3">
                  <div className="flex items-center gap-2.5 px-3.5 py-2 rounded-2xl bg-black/65 border border-white/15 backdrop-blur-md">
                    <Search className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
                    <input
                      type="text"
                      value={query}
                      onChange={(e) => {
                        const val = e.target.value;
                        setQuery(val);
                        if (val.trim().length > 0 && !drawerOpen) {
                          setDrawerOpen(true);
                        }
                      }}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') {
                          const first = filteredPublicApps[0];
                          if (first) {
                            launchApp(first);
                          } else if (query.trim()) {
                            setLaunchToast(`Google search: "${query.trim()}"`);
                          }
                        } else if (e.key === 'Escape') {
                          setQuery('');
                          setDrawerOpen(false);
                        }
                      }}
                      placeholder="Search apps..."
                      aria-label="Search apps"
                      className="w-full bg-transparent text-sm text-white placeholder:text-neutral-400 focus:outline-none"
                    />
                    {query && (
                      <button
                        type="button"
                        onClick={() => setQuery('')}
                        className="p-1 text-neutral-400 hover:text-white"
                        aria-label="Clear search"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => setQuickSettingsOpen((v) => !v)}
                      className="p-1.5 -mr-1 rounded-lg text-white/85 hover:text-white hover:bg-white/10 transition-colors"
                      aria-label="Quick settings"
                    >
                      <MoreHorizontal className="w-4 h-4" />
                    </button>
                  </div>

                  {/* Quick Settings Popover (Wi-Fi, Bluetooth, Display, Sound, Fluix settings) */}
                  {quickSettingsOpen && (
                    <div className="absolute right-4 top-16 w-52 rounded-2xl bg-neutral-900/95 border border-white/15 shadow-2xl p-1.5 z-30 backdrop-blur-xl">
                      <button
                        type="button"
                        onClick={() =>
                          setQuickToggles((t) => ({ ...t, wifi: !t.wifi }))
                        }
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                      >
                        <span className="flex items-center gap-2.5">
                          <Wifi className="w-3.5 h-3.5" style={{ color: quickToggles.wifi ? accentHex : '#71717A' }} />
                          Wi-Fi
                        </span>
                        <span className="text-[11px] text-neutral-400">{quickToggles.wifi ? 'On' : 'Off'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          setQuickToggles((t) => ({ ...t, bluetooth: !t.bluetooth }))
                        }
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                      >
                        <span className="flex items-center gap-2.5">
                          <Bluetooth className="w-3.5 h-3.5" style={{ color: quickToggles.bluetooth ? accentHex : '#71717A' }} />
                          Bluetooth
                        </span>
                        <span className="text-[11px] text-neutral-400">{quickToggles.bluetooth ? 'On' : 'Off'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setQuickSettingsOpen(false);
                          setLaunchToast('Opened Android Display settings');
                        }}
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                      >
                        <span className="flex items-center gap-2.5">
                          <Sun className="w-3.5 h-3.5 text-neutral-300" />
                          Display
                        </span>
                        <ChevronRight className="w-3.5 h-3.5 text-neutral-500" />
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setQuickSettingsOpen(false);
                          setLaunchToast('Opened Android Sound settings');
                        }}
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                      >
                        <span className="flex items-center gap-2.5">
                          <Volume2 className="w-3.5 h-3.5 text-neutral-300" />
                          Sound
                        </span>
                        <ChevronRight className="w-3.5 h-3.5 text-neutral-500" />
                      </button>
                      <div className="my-1 border-t border-white/10" />
                      <button
                        type="button"
                        onClick={() => {
                          setQuickSettingsOpen(false);
                          setDrawerOpen(false);
                          setScreen('settings');
                        }}
                        className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs font-medium hover:bg-white/10 transition-colors"
                        style={{ color: accentHex }}
                      >
                        <span className="flex items-center gap-2.5">
                          <Sliders className="w-3.5 h-3.5" />
                          Fluix settings
                        </span>
                        <ChevronRight className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  )}
                </div>

                {/* Empty Minimal Home Canvas + Optional Floating Pinned Shortcuts */}
                {!drawerOpen && (
                  <div
                    data-home-canvas="true"
                    className="relative z-10 flex-1 flex flex-col justify-end items-center pb-7 px-4"
                  >
                    {prefs.pinnedShortcuts.length > 0 && (
                      <div className="flex items-center gap-3.5">
                        {prefs.pinnedShortcuts.map((pin) => (
                          <button
                            key={pin.id}
                            type="button"
                            onClick={() => setLaunchToast(`Opened pinned shortcut: ${pin.label}`)}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              removePin(pin.id);
                            }}
                            title="Right-click to unpin (simulates long-press)"
                            className={`w-11 h-11 ${shapeClass} bg-black/65 border border-white/20 backdrop-blur-md flex items-center justify-center text-xs font-semibold hover:scale-105 transition-transform`}
                            style={{ color: pin.customTint || accentHex }}
                          >
                            {pin.iconKey}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                {/* Animated App Drawer (slide + fade driven by drawerOpen progress) */}
                <div
                  className="absolute inset-x-0 top-[76px] bottom-0 z-10 flex flex-col px-4 pb-5 overflow-y-auto no-scrollbar"
                  style={{
                    opacity: drawerOpen ? 1 : 0,
                    transform: drawerOpen ? 'translateY(0px)' : 'translateY(38px)',
                    pointerEvents: drawerOpen ? 'auto' : 'none',
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  {/* Smart Suggestions Row (4 apps for active time bucket) */}
                  {!query.trim() && (
                    <div className="mb-4">
                      <div className="flex items-center justify-between mb-2 px-1">
                        <span className="text-[11px] font-medium text-neutral-400">
                          Suggestions · {TIME_BUCKETS.find((b) => b.id === timeBucket)?.label}
                        </span>
                      </div>
                      <div className="grid grid-cols-4 gap-2">
                        {smartSuggestions.map((app) => (
                          <button
                            key={`sug-${app.packageName}`}
                            type="button"
                            onClick={() => launchApp(app)}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              setContextApp(app);
                            }}
                            className="flex flex-col items-center gap-1.5 py-2 rounded-xl hover:bg-white/10 transition-colors"
                          >
                            <div
                              className={`w-10 h-10 ${shapeClass} flex items-center justify-center text-xs font-semibold border border-white/15`}
                              style={{ backgroundColor: app.accentHex }}
                            >
                              {app.packageName === 'com.fluix.launcher' ? (
                                <FluixAppIcon size="sm" />
                              ) : (
                                app.monogram
                              )}
                            </div>
                            <span className="text-[11px] text-white/90 truncate max-w-[64px]">
                              {app.label}
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Private Apps Row */}
                  <div className="mb-3">
                    <button
                      type="button"
                      onClick={() => {
                        if (privateUnlocked) {
                          setPrivateUnlocked(false);
                        } else {
                          setBiometricOpen(true);
                        }
                      }}
                      className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-white/[0.07] border border-white/10 hover:bg-white/[0.11] transition-colors"
                    >
                      <span className="flex items-center gap-2 text-xs font-medium text-white">
                        {privateUnlocked ? (
                          <Unlock className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        ) : (
                          <Lock className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        )}
                        Private
                      </span>
                      <span className="text-[11px] text-neutral-400">
                        {privateUnlocked
                          ? `${filteredPrivateApps.length} unlocked · tap to lock`
                          : 'Tap to unlock'}
                      </span>
                    </button>

                    {privateUnlocked && (
                      <div className="mt-1.5 space-y-0.5 pl-1">
                        {filteredPrivateApps.length === 0 ? (
                          <p className="text-[11px] text-neutral-500 px-3 py-2">
                            No private apps match. Right-click any app to move to Private.
                          </p>
                        ) : (
                          filteredPrivateApps.map((app) => (
                            <div
                              key={`priv-${app.packageName}`}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                setContextApp(app);
                              }}
                              className="group flex items-center justify-between px-2 py-1.5 rounded-xl hover:bg-white/10 transition-colors"
                            >
                              <button
                                type="button"
                                onClick={() => launchApp(app)}
                                className="flex-1 flex items-center gap-3 text-left"
                              >
                                <div
                                  className={`w-8 h-8 ${shapeClass} flex items-center justify-center text-[11px] font-semibold border border-white/15`}
                                  style={{ backgroundColor: app.accentHex }}
                                >
                                  {app.monogram}
                                </div>
                                <span className="text-sm text-white">{app.label}</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => setContextApp(app)}
                                className="opacity-0 group-hover:opacity-100 p-1 text-neutral-400 hover:text-white"
                                title="App actions"
                              >
                                <MoreHorizontal className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          ))
                        )}
                      </div>
                    )}
                  </div>

                  {/* All Non-Private Apps A-Z */}
                  <div className="space-y-0.5">
                    {filteredPublicApps.map((app) => (
                      <div
                        key={app.packageName}
                        onContextMenu={(e) => {
                          e.preventDefault();
                          setContextApp(app);
                        }}
                        className="group flex items-center justify-between px-2 py-1.5 rounded-xl hover:bg-white/10 transition-colors"
                      >
                        <button
                          type="button"
                          onClick={() => launchApp(app)}
                          className="flex-1 flex items-center gap-3 text-left"
                        >
                          {app.packageName === 'com.fluix.launcher' ? (
                            <div className={`w-8 h-8 ${shapeClass} bg-white flex items-center justify-center`}>
                              <FourPointStar className="w-4 h-4" color="#000" />
                            </div>
                          ) : (
                            <div
                              className={`w-8 h-8 ${shapeClass} flex items-center justify-center text-[11px] font-semibold border border-white/15`}
                              style={{ backgroundColor: app.accentHex }}
                            >
                              {app.monogram}
                            </div>
                          )}
                          <span className="text-sm text-white">{app.label}</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => setContextApp(app)}
                          className="opacity-0 group-hover:opacity-100 p-1 text-neutral-400 hover:text-white"
                          title="App options (simulate long-press)"
                        >
                          <MoreHorizontal className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}

                    {query.trim() && filteredPublicApps.length === 0 && (
                      <button
                        type="button"
                        onClick={() => setLaunchToast(`Google search: "${query.trim()}"`)}
                        className="w-full mt-2 flex items-center gap-2.5 px-3 py-3 rounded-xl bg-white/10 text-xs font-medium hover:bg-white/15 transition-colors"
                        style={{ color: accentHex }}
                      >
                        <Globe className="w-4 h-4" />
                        Search Google for "{query.trim()}"
                      </button>
                    )}
                  </div>
                </div>

                {/* App Long-Press Context Sheet */}
                {contextApp && (
                  <div className="absolute inset-0 z-30 bg-black/70 backdrop-blur-sm flex items-end p-3">
                    <div className="w-full rounded-2xl bg-neutral-900 border border-white/15 p-3 space-y-1.5">
                      <div className="flex items-center justify-between px-2 pb-1.5 border-b border-white/10">
                        <span className="text-xs font-semibold text-white">{contextApp.label}</span>
                        <button
                          type="button"
                          onClick={() => setContextApp(null)}
                          className="text-neutral-400 hover:text-white"
                        >
                          <X className="w-4 h-4" />
                        </button>
                      </div>
                      <button
                        type="button"
                        onClick={() => togglePrivatePackage(contextApp.packageName)}
                        className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-xs text-white hover:bg-white/10 text-left"
                      >
                        <Lock className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        {prefs.privatePackages.includes(contextApp.packageName)
                          ? 'Remove from Private'
                          : 'Move to Private'}
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          const target = contextApp;
                          setContextApp(null);
                          setDrawerOpen(false);
                          simulateExternalPinRequest(target);
                        }}
                        className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-xl text-xs text-white hover:bg-white/10 text-left"
                      >
                        <ExternalLink className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        Simulate PinActivity shortcut
                      </button>
                    </div>
                  </div>
                )}

                {/* BiometricPrompt Simulation Modal */}
                {biometricOpen && (
                  <div className="absolute inset-0 z-40 bg-black/75 backdrop-blur-md flex items-end p-3">
                    <div className="w-full rounded-3xl bg-neutral-900 border border-white/15 p-5 space-y-4">
                      <div className="flex items-center justify-between">
                        <div>
                          <h4 className="text-sm font-semibold text-white">Unlock Private Apps</h4>
                          <p className="text-[11px] text-neutral-400">
                            BiometricPrompt · Biometric or PIN 1234
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => {
                            setBiometricOpen(false);
                            setPinError('');
                          }}
                          className="text-neutral-400 hover:text-white"
                        >
                          <X className="w-4 h-4" />
                        </button>
                      </div>

                      <button
                        type="button"
                        onClick={() => {
                          setPrivateUnlocked(true);
                          setBiometricOpen(false);
                          setPinError('');
                        }}
                        className="w-full py-3 rounded-2xl bg-white/10 hover:bg-white/15 flex items-center justify-center gap-2 text-xs font-medium text-white transition-colors"
                      >
                        <Fingerprint className="w-5 h-5" style={{ color: accentHex }} />
                        Use Fingerprint / Face
                      </button>

                      <form onSubmit={handlePinSubmit} className="flex gap-2">
                        <input
                          type="password"
                          value={pinInput}
                          onChange={(e) => setPinInput(e.target.value)}
                          placeholder="Device PIN (1234)"
                          className="flex-1 px-3 py-2 rounded-xl bg-black border border-white/15 text-xs text-white focus:outline-none"
                        />
                        <button
                          type="submit"
                          className="px-3.5 py-2 rounded-xl text-xs font-semibold text-black"
                          style={{ backgroundColor: accentHex }}
                        >
                          Unlock
                        </button>
                      </form>
                      {pinError && <p className="text-[11px] text-amber-400">{pinError}</p>}
                    </div>
                  </div>
                )}

                {/* Simulated Notification Shade (Accessibility GLOBAL_ACTION_NOTIFICATIONS) */}
                {notifShadeOpen && (
                  <div
                    onClick={() => setNotifShadeOpen(false)}
                    className="absolute inset-0 z-40 bg-black/85 backdrop-blur-xl p-4 flex flex-col justify-between"
                  >
                    <div className="space-y-3 pt-2">
                      <div className="flex items-center justify-between text-xs text-neutral-400">
                        <span>Notifications</span>
                        <span>Tap anywhere to dismiss</span>
                      </div>
                      <div className="rounded-2xl bg-white/10 border border-white/10 p-3.5">
                        <p className="text-xs font-medium text-white">Fluix Accessibility Service</p>
                        <p className="text-[11px] text-neutral-400 mt-0.5">
                          GLOBAL_ACTION_NOTIFICATIONS triggered via swipe down.
                        </p>
                      </div>
                    </div>
                    <div className="w-10 h-1 rounded-full bg-white/30 mx-auto" />
                  </div>
                )}

                {/* Simulated Screen Lock (Accessibility GLOBAL_ACTION_LOCK_SCREEN) */}
                {lockedOverlay && (
                  <div
                    onClick={() => setLockedOverlay(false)}
                    className="absolute inset-0 z-50 bg-black flex flex-col items-center justify-center p-6 text-center cursor-pointer"
                  >
                    <Lock className="w-6 h-6 mb-3" style={{ color: accentHex }} />
                    <p className="text-2xl font-display font-bold tabular-nums">00:41</p>
                    <p className="text-xs text-neutral-500 mt-2">
                      Screen locked via FluixAccess · Tap to wake
                    </p>
                  </div>
                )}

                {/* PinActivity External Request Dialog */}
                {pendingPinRequest && (
                  <div className="absolute inset-0 z-40 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4">
                    <div className="w-full rounded-2xl bg-neutral-900 border border-white/15 p-4 space-y-3">
                      <p className="text-xs font-semibold text-white">Pin shortcut to Fluix?</p>
                      <p className="text-[11px] text-neutral-400">
                        LauncherApps.PinItemRequest from external icon changer:
                        <span className="block font-mono text-neutral-300 mt-1 break-all">
                          {pendingPinRequest.packageName}\u0001{pendingPinRequest.shortcutId}
                        </span>
                      </p>
                      <div className="flex gap-2 justify-end pt-1">
                        <button
                          type="button"
                          onClick={() => setPendingPinRequest(null)}
                          className="px-3 py-1.5 rounded-lg text-xs text-neutral-300 hover:bg-white/10"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          onClick={acceptPinRequest}
                          className="px-3 py-1.5 rounded-lg text-xs font-semibold text-black"
                          style={{ backgroundColor: accentHex }}
                        >
                          Add to Home
                        </button>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* SCREEN: WELCOME TO FLUIX (MainActivity.kt Stage 1) */}
            {screen === 'settings_welcome' && (
              <div className="flex-1 bg-black flex flex-col items-center justify-center p-6 text-center">
                <div className="animate-pulse">
                  <FluixAppIcon size="lg" />
                </div>
                <h3 className="mt-6 text-xl font-display font-bold text-white">Welcome to Fluix</h3>
                <p className="mt-1.5 text-xs text-neutral-400">A quiet space for your phone.</p>
                <button
                  type="button"
                  onClick={() => setScreen('settings_loading')}
                  className="mt-8 px-5 py-2.5 rounded-xl bg-white text-black text-xs font-semibold hover:bg-neutral-200 transition-colors"
                >
                  Continue
                </button>
              </div>
            )}

            {/* SCREEN: LOADING (MainActivity.kt Stage 2) */}
            {screen === 'settings_loading' && (
              <div className="flex-1 bg-black flex flex-col items-center justify-center p-6">
                <div className="w-7 h-7 rounded-full border-2 border-white/20 border-t-white animate-spin" />
                <p className="mt-4 text-xs text-neutral-400">Preparing Fluix...</p>
              </div>
            )}

            {/* SCREEN: FLUIX SETTINGS APP (MainActivity.kt + Extra.kt + Updater.kt) */}
            {screen === 'settings' && (
              <div className="flex-1 bg-black overflow-y-auto no-scrollbar p-4 space-y-3">
                {/* Header */}
                <div className="flex items-center justify-between pb-1">
                  <div className="flex items-center gap-2.5">
                    <FluixAppIcon size="sm" />
                    <div>
                      <h3 className="text-base font-display font-bold leading-tight">Fluix</h3>
                      <p className="text-[11px] text-neutral-400">No app list · settings only</p>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setScreen('home')}
                    className="px-2.5 py-1.5 rounded-lg bg-white/10 text-[11px] text-white hover:bg-white/15"
                  >
                    Home
                  </button>
                </div>

                {/* System Setup */}
                <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-2.5">
                  <p className="text-xs font-semibold text-white">System Setup</p>
                  <div className="grid grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        setPrefs((p) => ({ ...p, isDefaultLauncher: !p.isDefaultLauncher }))
                      }
                      className="px-2.5 py-2 rounded-xl text-[11px] font-semibold text-black transition-colors"
                      style={{ backgroundColor: prefs.isDefaultLauncher ? accentHex : '#E4E4E7' }}
                    >
                      {prefs.isDefaultLauncher ? 'Default Home: On' : 'Set default launcher'}
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setPrefs((p) => ({
                          ...p,
                          accessibilityEnabled: !p.accessibilityEnabled,
                        }))
                      }
                      className="px-2.5 py-2 rounded-xl border border-white/15 text-[11px] text-white hover:bg-white/10"
                    >
                      {prefs.accessibilityEnabled ? 'Gestures: Enabled' : 'Enable gesture service'}
                    </button>
                  </div>
                </div>

                {/* Gestures (Extra.kt) */}
                <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-2.5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-white">Gestures</span>
                    <button
                      type="button"
                      onClick={() =>
                        setPrefs((p) => ({ ...p, gesturesEnabled: !p.gesturesEnabled }))
                      }
                      className={`px-2 py-0.5 rounded-md text-[11px] font-medium ${
                        prefs.gesturesEnabled
                          ? 'bg-white text-black'
                          : 'bg-neutral-800 text-neutral-400'
                      }`}
                    >
                      {prefs.gesturesEnabled ? 'Enabled' : 'Off'}
                    </button>
                  </div>

                  {(['swipeUp', 'swipeDown', 'doubleTap'] as const).map((gKey) => (
                    <div key={gKey} className="space-y-1">
                      <span className="text-[11px] text-neutral-400">
                        {gKey === 'swipeUp'
                          ? 'Swipe up'
                          : gKey === 'swipeDown'
                          ? 'Swipe down'
                          : 'Double tap'}
                      </span>
                      <div className="flex flex-wrap gap-1">
                        {(['drawer', 'notifications', 'lock', 'quick_settings', 'none'] as GestureAction[]).map(
                          (act) => {
                            const active = prefs[gKey] === act;
                            return (
                              <button
                                key={act}
                                type="button"
                                onClick={() => setPrefs((p) => ({ ...p, [gKey]: act }))}
                                className="px-2 py-1 rounded-lg text-[10px] font-medium transition-colors"
                                style={{
                                  backgroundColor: active ? accentHex : '#1E1E24',
                                  color: active ? '#000' : '#E4E4E7',
                                }}
                              >
                                {act === 'quick_settings'
                                  ? 'Quick'
                                  : act.charAt(0).toUpperCase() + act.slice(1)}
                              </button>
                            );
                          }
                        )}
                      </div>
                    </div>
                  ))}
                </div>

                {/* Look & Motion */}
                <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-3">
                  <p className="text-xs font-semibold text-white">Look & Motion</p>

                  <div className="flex gap-1.5">
                    {(['fluid', 'soft', 'sharp', 'bounce'] as AnimationStyle[]).map((st) => {
                      const active = prefs.animStyle === st;
                      return (
                        <button
                          key={st}
                          type="button"
                          onClick={() => setPrefs((p) => ({ ...p, animStyle: st }))}
                          className="flex-1 py-1.5 rounded-lg text-[11px] font-medium"
                          style={{
                            backgroundColor: active ? accentHex : '#1E1E24',
                            color: active ? '#000' : '#E4E4E7',
                          }}
                        >
                          {st.charAt(0).toUpperCase() + st.slice(1)}
                        </button>
                      );
                    })}
                  </div>

                  <div>
                    <div className="flex justify-between text-[11px] text-neutral-400 mb-1">
                      <span>Intensity</span>
                      <span className="tabular-nums">{prefs.animIntensity.toFixed(1)}x</span>
                    </div>
                    <input
                      type="range"
                      min={0.3}
                      max={2.0}
                      step={0.1}
                      value={prefs.animIntensity}
                      onChange={(e) =>
                        setPrefs((p) => ({ ...p, animIntensity: parseFloat(e.target.value) }))
                      }
                      className="w-full accent-white"
                    />
                  </div>

                  <div className="flex items-center justify-between">
                    <span className="text-[11px] text-neutral-200">Lightweight mode</span>
                    <button
                      type="button"
                      onClick={() =>
                        setPrefs((p) => ({ ...p, lightweightMode: !p.lightweightMode }))
                      }
                      className={`px-2 py-0.5 rounded-md text-[11px] font-medium ${
                        prefs.lightweightMode
                          ? 'bg-white text-black'
                          : 'bg-neutral-800 text-neutral-400'
                      }`}
                    >
                      {prefs.lightweightMode ? 'On' : 'Off'}
                    </button>
                  </div>

                  {/* Accent Hue + Saturation */}
                  <div className="space-y-1.5 pt-1 border-t border-white/10">
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="flex items-center gap-2 text-neutral-200">
                        <span
                          className="w-3.5 h-3.5 rounded-full border border-white/25 inline-block"
                          style={{ backgroundColor: accentHex }}
                        />
                        Accent Color
                      </span>
                      <span className="font-mono text-neutral-400">{accentHex}</span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={360}
                      value={prefs.accentHue}
                      onChange={(e) =>
                        setPrefs((p) => ({ ...p, accentHue: Number(e.target.value) }))
                      }
                      className="w-full accent-white"
                      aria-label="Accent hue"
                    />
                    <input
                      type="range"
                      min={0}
                      max={100}
                      value={prefs.accentSaturation}
                      onChange={(e) =>
                        setPrefs((p) => ({ ...p, accentSaturation: Number(e.target.value) }))
                      }
                      className="w-full accent-white"
                      aria-label="Accent saturation"
                    />
                  </div>

                  <div className="grid grid-cols-2 gap-2 pt-1">
                    <div>
                      <span className="text-[10px] text-neutral-400 block mb-1">
                        Opacity {Math.round(prefs.drawerAlpha * 100)}%
                      </span>
                      <input
                        type="range"
                        min={0.25}
                        max={0.98}
                        step={0.01}
                        value={prefs.drawerAlpha}
                        onChange={(e) =>
                          setPrefs((p) => ({ ...p, drawerAlpha: parseFloat(e.target.value) }))
                        }
                        className="w-full accent-white"
                      />
                    </div>
                    <div>
                      <span className="text-[10px] text-neutral-400 block mb-1">
                        Blur {prefs.drawerBlur}px
                      </span>
                      <input
                        type="range"
                        min={0}
                        max={36}
                        value={prefs.drawerBlur}
                        onChange={(e) =>
                          setPrefs((p) => ({ ...p, drawerBlur: Number(e.target.value) }))
                        }
                        className="w-full accent-white"
                      />
                    </div>
                  </div>

                  {/* Icon Shapes */}
                  <div className="flex gap-1.5 pt-1">
                    {(['circle', 'squircle', 'square'] as IconShape[]).map((sh) => {
                      const active = prefs.iconShape === sh;
                      return (
                        <button
                          key={sh}
                          type="button"
                          onClick={() => setPrefs((p) => ({ ...p, iconShape: sh }))}
                          className="flex-1 py-1.5 rounded-lg text-[11px] font-medium"
                          style={{
                            backgroundColor: active ? accentHex : '#1E1E24',
                            color: active ? '#000' : '#E4E4E7',
                          }}
                        >
                          {sh.charAt(0).toUpperCase() + sh.slice(1)}
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* Backup & Restore */}
                <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-2">
                  <p className="text-xs font-semibold text-white">Backup & Restore</p>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        navigator.clipboard?.writeText(JSON.stringify(prefs, null, 2));
                        setLaunchToast('Copied settings JSON');
                      }}
                      className="flex-1 py-2 rounded-xl border border-white/15 text-[11px] text-white hover:bg-white/10"
                    >
                      Copy JSON
                    </button>
                    <button
                      type="button"
                      onClick={() => setBackupRestoreOpen((v) => !v)}
                      className="flex-1 py-2 rounded-xl border border-white/15 text-[11px] text-white hover:bg-white/10"
                    >
                      Restore JSON
                    </button>
                  </div>
                  {backupRestoreOpen && (
                    <div className="space-y-2 pt-1">
                      <textarea
                        rows={3}
                        value={restoreText}
                        onChange={(e) => setRestoreText(e.target.value)}
                        placeholder="Paste Fluix JSON..."
                        className="w-full p-2 rounded-xl bg-black border border-white/15 font-mono text-[10px] text-white"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          try {
                            const parsed = JSON.parse(restoreText);
                            setPrefs((p) => ({ ...p, ...parsed }));
                            setBackupRestoreOpen(false);
                            setRestoreText('');
                            setLaunchToast('Settings restored');
                          } catch {
                            setLaunchToast('Invalid JSON');
                          }
                        }}
                        className="w-full py-1.5 rounded-lg text-[11px] font-semibold text-black"
                        style={{ backgroundColor: accentHex }}
                      >
                        Apply Backup
                      </button>
                    </div>
                  )}
                </div>

                {/* Updates (Updater.kt) */}
                <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-2.5">
                  <div className="flex items-center justify-between">
                    <p className="text-xs font-semibold text-white">Updates</p>
                    <button
                      type="button"
                      onClick={() => setScreen('settings_welcome')}
                      className="text-[10px] text-neutral-400 hover:text-white underline"
                    >
                      Replay First Launch
                    </button>
                  </div>
                  <p className="text-[11px] font-mono text-neutral-400">
                    Build #42 · a8f3c19 · latest
                  </p>
                  {updateStatus === 'checking' && (
                    <p className="text-[11px] text-neutral-300">Fetching version.json...</p>
                  )}
                  {updateStatus === 'uptodate' && (
                    <p className="text-[11px]" style={{ color: accentHex }}>
                      Up to date (OTA web bundle synced)
                    </p>
                  )}
                  {updateStatus === 'available' && (
                    <p className="text-[11px]" style={{ color: accentHex }}>
                      New build #43 available · OTA web bundle updated
                    </p>
                  )}
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setUpdateStatus('checking');
                        setTimeout(() => setUpdateStatus('available'), 650);
                      }}
                      className="flex-1 py-2 rounded-xl border border-white/15 text-[11px] text-white hover:bg-white/10"
                    >
                      Check updates
                    </button>
                    <button
                      type="button"
                      onClick={() => setScreen('web_activity')}
                      className="flex-1 py-2 rounded-xl border border-white/15 text-[11px] text-white hover:bg-white/10"
                    >
                      What's New
                    </button>
                  </div>
                  {updateStatus === 'available' && (
                    <button
                      type="button"
                      onClick={() => setLaunchToast('Opened Fluix.apk release download')}
                      className="w-full py-2 rounded-xl text-[11px] font-semibold text-black flex items-center justify-center gap-1.5"
                      style={{ backgroundColor: accentHex }}
                    >
                      <Download className="w-3.5 h-3.5" />
                      Download new APK
                    </button>
                  )}
                </div>
              </div>
            )}

            {/* SCREEN: WEB ACTIVITY (WebActivity.kt OTA preview) */}
            {screen === 'web_activity' && (
              <div className="flex-1 bg-[#08080a] flex flex-col">
                <div className="flex items-center justify-between px-4 py-2.5 border-b border-white/10">
                  <span className="text-xs font-medium text-neutral-300">WebActivity · What's New</span>
                  <button
                    type="button"
                    onClick={() => setScreen('settings')}
                    className="text-xs text-white hover:underline"
                  >
                    Close
                  </button>
                </div>
                <div className="flex-1 overflow-y-auto p-5 space-y-4">
                  <div className="flex items-center gap-3">
                    <FluixAppIcon size="md" />
                    <div>
                      <h4 className="text-base font-bold text-white">Fluix Release Notes</h4>
                      <p className="text-[11px] font-mono text-neutral-400">
                        Build #42 · a8f3c19 · {updateStatus === 'available' ? 'ota' : 'bundled'}
                      </p>
                    </div>
                  </div>
                  <div className="rounded-xl bg-[#121216] border border-[#24242b] p-4 space-y-2">
                    <h5 className="text-xs font-semibold text-white">Core Minimalism (v1.2)</h5>
                    <ul className="text-[11px] text-neutral-400 space-y-1.5 list-disc pl-4">
                      <li>Untouched wallpaper with search bar and optional pinned shortcuts.</li>
                      <li>Single-progress animated drawer with Android 12+ background blur.</li>
                      <li>Time-bucket smart suggestions and auto-locking Private vault.</li>
                    </ul>
                  </div>
                  <div className="rounded-xl bg-[#121216] border border-[#24242b] p-4 space-y-1.5">
                    <h5 className="text-xs font-semibold text-white">Over-the-Air Web Bundle</h5>
                    <p className="text-[11px] text-neutral-400">
                      Loaded from <code className="text-neutral-200">filesDir/web_ota/index.html</code> when available, falling back to bundled assets.
                    </p>
                  </div>
                </div>
              </div>
            )}

            {/* Toast Notification */}
            {launchToast && (
              <div className="absolute bottom-4 left-1/2 -translate-x-1/2 z-50 px-3.5 py-2 rounded-xl bg-neutral-900/95 border border-white/20 text-[11px] text-white whitespace-nowrap shadow-xl">
                {launchToast}
              </div>
            )}
          </div>
        </div>

        {/* Accessible Gesture Bar beneath Device Frame */}
        <div className="mt-3 flex flex-wrap items-center justify-center gap-1.5">
          <button
            type="button"
            onClick={() => {
              setScreen('home');
              runGesture(prefs.swipeUp);
            }}
            className="px-3 py-1.5 rounded-lg bg-white border border-neutral-200 text-xs font-medium text-neutral-800 hover:bg-neutral-100 transition-colors"
          >
            Swipe Up
          </button>
          <button
            type="button"
            onClick={() => {
              setScreen('home');
              if (drawerOpen) {
                setDrawerOpen(false);
                setQuery('');
              } else {
                runGesture(prefs.swipeDown);
              }
            }}
            className="px-3 py-1.5 rounded-lg bg-white border border-neutral-200 text-xs font-medium text-neutral-800 hover:bg-neutral-100 transition-colors"
          >
            Swipe Down
          </button>
          <button
            type="button"
            onClick={() => {
              setScreen('home');
              runGesture(prefs.doubleTap);
            }}
            className="px-3 py-1.5 rounded-lg bg-white border border-neutral-200 text-xs font-medium text-neutral-800 hover:bg-neutral-100 transition-colors"
          >
            Double Tap
          </button>
          <button
            type="button"
            onClick={() => setScreen(screen === 'home' ? 'settings' : 'home')}
            className="px-3 py-1.5 rounded-lg bg-neutral-900 text-xs font-medium text-white hover:bg-neutral-800 transition-colors"
          >
            {screen === 'home' ? 'Open Fluix App' : 'Back to Home'}
          </button>
        </div>
      </div>

      {/* Right Column: Live Environment & Preferences Workbench */}
      <div className="flex-1 w-full space-y-6">
        {/* Environment Controls */}
        <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-display font-semibold text-neutral-950">
                Device Environment & State
              </h2>
              <p className="text-sm text-neutral-500">
                Test untouched wallpapers, time-bucket suggestions, and external icon-changer pin intents.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setScreen('settings_welcome')}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-neutral-200 text-xs font-medium text-neutral-700 hover:bg-neutral-50 whitespace-nowrap"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Replay First Launch
            </button>
          </div>

          {/* Wallpaper Picker */}
          <div className="space-y-2">
            <label className="text-xs font-medium text-neutral-600 block">
              System Wallpaper (untouched on home screen)
            </label>
            <div className="grid grid-cols-3 gap-2.5">
              {(Object.keys(WALLPAPERS) as WallpaperId[]).map((id) => {
                const item = WALLPAPERS[id];
                const active = wallpaper === id;
                return (
                  <button
                    key={id}
                    type="button"
                    onClick={() => setWallpaper(id)}
                    className={`flex items-center gap-2.5 p-2.5 rounded-xl border text-left transition-colors ${
                      active
                        ? 'border-neutral-950 bg-neutral-50'
                        : 'border-neutral-200 hover:border-neutral-300'
                    }`}
                  >
                    <div className={`w-7 h-7 rounded-lg overflow-hidden shrink-0 ${item.bgClass}`}>
                      {item.src && (
                        <img
                          src={item.src}
                          alt={item.label}
                          referrerPolicy="no-referrer"
                          className="w-full h-full object-cover"
                        />
                      )}
                    </div>
                    <span className="text-xs font-medium text-neutral-900 truncate">
                      {item.label}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Time Bucket Switcher */}
          <div className="space-y-2">
            <label className="text-xs font-medium text-neutral-600 block">
              Active Time Bucket (drives top 4 Smart Suggestions)
            </label>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              {TIME_BUCKETS.map((b) => {
                const active = timeBucket === b.id;
                return (
                  <button
                    key={b.id}
                    type="button"
                    onClick={() => setTimeBucket(b.id)}
                    className={`px-3 py-2 rounded-xl border text-left transition-colors ${
                      active
                        ? 'bg-neutral-950 text-white border-neutral-950'
                        : 'bg-white text-neutral-800 border-neutral-200 hover:bg-neutral-50'
                    }`}
                  >
                    <div className="text-xs font-medium">{b.label}</div>
                    <div className={`text-[11px] tabular-nums ${active ? 'text-neutral-300' : 'text-neutral-500'}`}>
                      {b.hours}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          {/* External Icon-Changer PinActivity Tester */}
          <div className="pt-4 border-t border-neutral-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <p className="text-sm font-medium text-neutral-900">
                Test PinActivity (CONFIRM_PIN_SHORTCUT)
              </p>
              <p className="text-xs text-neutral-500">
                Simulates your icon-changer app pinning a custom shortcut while Fluix is default Home.
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                setScreen('home');
                setDrawerOpen(false);
                simulateExternalPinRequest(apps[Math.floor(Math.random() * 6)]);
              }}
              className="px-3.5 py-2 rounded-xl bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 transition-colors whitespace-nowrap shrink-0"
            >
              Send Pin Request
            </button>
          </div>
        </div>

        {/* Live Prefs Snapshot */}
        <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-base font-display font-semibold text-neutral-950">
                Live Prefs State (Prefs.kt)
              </h3>
              <p className="text-xs text-neutral-500">
                Changes made inside the Fluix Settings app or drawer update this JSON structure in real time.
              </p>
            </div>
            <button
              type="button"
              onClick={() => navigator.clipboard?.writeText(JSON.stringify(prefs, null, 2))}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-neutral-200 text-xs font-medium text-neutral-700 hover:bg-neutral-50"
            >
              <Copy className="w-3.5 h-3.5" />
              Copy JSON
            </button>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Default Home</span>
              <span className="font-medium text-neutral-900 flex items-center gap-1 mt-0.5">
                {prefs.isDefaultLauncher ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <X className="w-3.5 h-3.5 text-rose-600" />}
                {prefs.isDefaultLauncher ? 'Active' : 'Inactive'}
              </span>
            </div>
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Accessibility</span>
              <span className="font-medium text-neutral-900 flex items-center gap-1 mt-0.5">
                <Shield className="w-3.5 h-3.5 text-neutral-700" />
                {prefs.accessibilityEnabled ? 'Connected' : 'Disabled'}
              </span>
            </div>
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Private Apps</span>
              <span className="font-medium text-neutral-900 tabular-nums mt-0.5 block">
                {prefs.privatePackages.length} hidden
              </span>
            </div>
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Pinned Shortcuts</span>
              <span className="font-medium text-neutral-900 tabular-nums mt-0.5 block">
                {prefs.pinnedShortcuts.length} pinned
              </span>
            </div>
          </div>

          <pre className="p-4 rounded-xl bg-neutral-950 text-neutral-200 font-mono text-[11px] leading-relaxed overflow-x-auto max-h-60">
            {JSON.stringify(
              {
                gesturesEnabled: prefs.gesturesEnabled,
                swipeUp: prefs.swipeUp,
                swipeDown: prefs.swipeDown,
                doubleTap: prefs.doubleTap,
                animStyle: prefs.animStyle,
                animIntensity: prefs.animIntensity,
                lightweightMode: prefs.lightweightMode,
                accentHex,
                drawerAlpha: prefs.drawerAlpha,
                drawerBlur: prefs.drawerBlur,
                iconShape: prefs.iconShape,
                privatePackages: prefs.privatePackages,
                pinnedShortcuts: prefs.pinnedShortcuts.map(
                  (p) => `${p.packageName}\\u0001${p.shortcutId}`
                ),
              },
              null,
              2
            )}
          </pre>
        </div>
      </div>
    </div>
  );
};
