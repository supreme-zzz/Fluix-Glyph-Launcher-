import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bluetooth,
  Calculator,
  Camera,
  Check,
  ChevronRight,
  ChevronUp,
  Clock,
  Compass,
  Copy,
  Download,
  ExternalLink,
  FileText,
  Fingerprint,
  Folder,
  GitBranch,
  Globe,
  Home,
  Image as ImageIcon,
  Lock,
  Mail,
  MapPin,
  MessageSquare,
  MoreHorizontal,
  Music,
  Phone,
  Pin,
  RefreshCw,
  Search,
  Settings,
  Shield,
  Sliders,
  Sun,
  Terminal as TerminalIcon,
  Unlock,
  Users,
  Volume2,
  Wallet,
  Wifi,
  X,
} from 'lucide-react';
import {
  AndroidAppItem,
  AnimationStyle,
  FluixPrefs,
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
type SettingsRoute = 'menu' | 'launcher' | 'pinning' | 'look' | 'private' | 'backup';

function renderAppGlyph(packageName: string, monogram: string) {
  const cls = 'w-4 h-4 text-white';
  switch (packageName) {
    case 'com.android.calculator2':
      return <Calculator className={cls} />;
    case 'com.android.camera2':
      return <Camera className={cls} />;
    case 'com.google.android.deskclock':
      return <Clock className={cls} />;
    case 'com.android.contacts':
      return <Users className={cls} />;
    case 'com.android.documentsui':
      return <Folder className={cls} />;
    case 'com.google.android.apps.photos':
      return <ImageIcon className={cls} />;
    case 'com.github.android':
      return <GitBranch className={cls} />;
    case 'com.google.android.gm':
      return <Mail className={cls} />;
    case 'com.google.android.apps.maps':
      return <MapPin className={cls} />;
    case 'com.google.android.apps.messaging':
      return <MessageSquare className={cls} />;
    case 'org.mozilla.firefox':
      return <Compass className={cls} />;
    case 'md.obsidian':
      return <FileText className={cls} />;
    case 'com.android.dialer':
      return <Phone className={cls} />;
    case 'com.android.settings':
      return <Settings className={cls} />;
    case 'org.thoughtcrime.securesms':
      return <Shield className={cls} />;
    case 'com.spotify.music':
      return <Music className={cls} />;
    case 'com.termux':
      return <TerminalIcon className={cls} />;
    case 'com.authenticator.vault':
      return <KeyBadge />;
    case 'com.bank.mobile':
      return <Wallet className={cls} />;
    default:
      return <span className="text-[11px] font-semibold text-white">{monogram}</span>;
  }
}

const KeyBadge: React.FC = () => <Lock className="w-4 h-4 text-white" />;

const AppIconTile: React.FC<{
  app: AndroidAppItem;
  shapeClass: string;
  sizeClass?: string;
}> = ({ app, shapeClass, sizeClass = 'w-9 h-9' }) => {
  if (app.packageName === 'com.fluix.launcher') {
    return (
      <div className={`${sizeClass} ${shapeClass} bg-white flex items-center justify-center shadow-sm shrink-0`}>
        <FourPointStar className="w-4 h-4" color="#000" />
      </div>
    );
  }
  return (
    <div
      className={`${sizeClass} ${shapeClass} flex items-center justify-center shadow-sm shrink-0`}
      style={{ backgroundColor: app.accentHex }}
    >
      {renderAppGlyph(app.packageName, app.monogram)}
    </div>
  );
};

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
  const [settingsRoute, setSettingsRoute] = useState<SettingsRoute>('menu');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [quickSettingsOpen, setQuickSettingsOpen] = useState(false);
  const [quickToggles, setQuickToggles] = useState({ wifi: true, bluetooth: false });
  const [privateUnlocked, setPrivateUnlocked] = useState(false);
  const [biometricOpen, setBiometricOpen] = useState(false);
  const [pinInput, setPinInput] = useState('');
  const [pinError, setPinError] = useState('');
  const [launchToast, setLaunchToast] = useState<string | null>(null);
  const [pendingPinRequest, setPendingPinRequest] = useState<PinnedShortcut | null>(null);
  const [backupRestoreOpen, setBackupRestoreOpen] = useState(false);
  const [restoreText, setRestoreText] = useState('');
  const [updateStatus, setUpdateStatus] = useState<'idle' | 'checking' | 'uptodate' | 'available'>('idle');
  const [contextApp, setContextApp] = useState<AndroidAppItem | null>(null);

  const dragStartY = useRef<number | null>(null);

  const accentHex = useMemo(
    () => hslToHex(prefs.accentHue, prefs.accentSaturation, 60),
    [prefs.accentHue, prefs.accentSaturation]
  );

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

  useEffect(() => {
    if (!drawerOpen) {
      setPrivateUnlocked(false);
      setContextApp(null);
    }
  }, [drawerOpen]);

  useEffect(() => {
    if (screen !== 'settings_loading') return;
    const t = setTimeout(() => setScreen('settings'), 900);
    return () => clearTimeout(t);
  }, [screen]);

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

  const launchApp = (app: AndroidAppItem) => {
    if (app.packageName === 'com.fluix.launcher') {
      setDrawerOpen(false);
      setQuery('');
      setSettingsRoute('menu');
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
      setLaunchToast('Set Fluix as default Home first');
      return;
    }
    if (!prefs.shortcutPinningEnabled) {
      setLaunchToast('Enable Shortcut Pinning in Fluix Main Menu');
      return;
    }
    setPendingPinRequest({
      id: `${app.packageName}\u0001custom_${Date.now()}`,
      packageName: app.packageName,
      shortcutId: `custom_${app.label.toLowerCase().replace(/\s+/g, '_')}`,
      label: app.label,
      iconKey: app.monogram,
      customTint: app.accentHex,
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

    if (dy < -48 && !drawerOpen) {
      setDrawerOpen(true);
      return;
    }
    if (dy > 48 && drawerOpen) {
      setDrawerOpen(false);
      setQuery('');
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
        <div className="relative w-[340px] h-[690px] rounded-[42px] bg-neutral-950 p-[10px] border border-neutral-800 shadow-2xl select-none">
          <div className="absolute top-[18px] left-1/2 -translate-x-1/2 w-3.5 h-3.5 rounded-full bg-black border border-neutral-800 z-40" />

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
                onPointerDown={handleCanvasPointerDown}
                onPointerUp={handleCanvasPointerUp}
                className={`relative flex-1 flex flex-col overflow-hidden ${wp.bgClass}`}
              >
                {wp.src && (
                  <img
                    src={wp.src}
                    alt={wp.label}
                    referrerPolicy="no-referrer"
                    draggable={false}
                    className="absolute inset-0 w-full h-full object-cover pointer-events-none"
                  />
                )}

                {/* Animated Drawer Backdrop + Window Blur */}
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

                {/* Top Search Bar */}
                <div className="relative z-20 px-4 pt-3">
                  <div
                    className="flex items-center gap-2.5 px-3.5 py-2 rounded-2xl bg-black/68 backdrop-blur-md"
                    style={{
                      border: `1px solid ${drawerOpen ? `${accentHex}88` : 'rgba(255,255,255,0.16)'}`,
                      transition: `border-color ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                    }}
                  >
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
                        className="p-1 text-neutral-400 hover:text-white transition-transform active:scale-90"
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

                  {/* Animated Quick Settings Popover */}
                  <div
                    className="absolute right-4 top-16 w-52 rounded-2xl bg-neutral-900/95 border border-white/15 shadow-2xl p-1.5 z-30 backdrop-blur-xl origin-top-right"
                    style={{
                      opacity: quickSettingsOpen ? 1 : 0,
                      transform: quickSettingsOpen ? 'scale(1) translateY(0)' : 'scale(0.92) translateY(-6px)',
                      pointerEvents: quickSettingsOpen ? 'auto' : 'none',
                      transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                    }}
                  >
                    <button
                      type="button"
                      onClick={() => setQuickToggles((t) => ({ ...t, wifi: !t.wifi }))}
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
                      onClick={() => setQuickToggles((t) => ({ ...t, bluetooth: !t.bluetooth }))}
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
                        setSettingsRoute('menu');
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
                </div>

                {/* Empty Minimal Home Canvas + Full-Color Pinned Shortcuts + Apps Cue */}
                {!drawerOpen && (
                  <div className="relative z-10 flex-1 flex flex-col justify-end items-center pb-5 px-4 gap-3.5">
                    {prefs.pinnedShortcuts.length > 0 && (
                      <div className="flex items-center gap-3.5">
                        {prefs.pinnedShortcuts.map((pin) => {
                          const linkedApp = apps.find((a) => a.packageName === pin.packageName);
                          return (
                            <button
                              key={pin.id}
                              type="button"
                              onClick={() => setLaunchToast(`Opened pinned shortcut: ${pin.label}`)}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                removePin(pin.id);
                              }}
                              title="Right-click to unpin (simulates long-press)"
                              className={`w-12 h-12 ${shapeClass} flex items-center justify-center shadow-lg hover:scale-105 active:scale-90 transition-transform`}
                              style={{ backgroundColor: pin.customTint || linkedApp?.accentHex || '#3B82F6' }}
                            >
                              {renderAppGlyph(pin.packageName, pin.iconKey)}
                            </button>
                          );
                        })}
                      </div>
                    )}

                    <button
                      type="button"
                      onClick={() => setDrawerOpen(true)}
                      className="inline-flex items-center gap-1 px-3.5 py-1.5 rounded-full bg-black/45 border border-white/15 text-xs text-white/90 hover:bg-black/65 active:scale-95 transition-all"
                    >
                      <ChevronUp className="w-3.5 h-3.5" style={{ color: accentHex }} />
                      Apps
                    </button>
                  </div>
                )}

                {/* Animated App Drawer (slide + fade + scale) */}
                <div
                  className="absolute inset-x-0 top-[76px] bottom-0 z-10 flex flex-col px-4 pb-5 overflow-y-auto no-scrollbar"
                  style={{
                    opacity: drawerOpen ? 1 : 0,
                    transform: drawerOpen ? 'translateY(0px) scale(1)' : 'translateY(42px) scale(0.96)',
                    pointerEvents: drawerOpen ? 'auto' : 'none',
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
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
                            className="flex flex-col items-center gap-1.5 py-2 rounded-xl hover:bg-white/10 active:scale-95 transition-all"
                          >
                            <AppIconTile app={app} shapeClass={shapeClass} sizeClass="w-11 h-11" />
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
                      className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-white/[0.07] border border-white/10 hover:bg-white/[0.11] active:scale-[0.99] transition-all"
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
                                <AppIconTile app={app} shapeClass={shapeClass} sizeClass="w-9 h-9" />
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

                  {/* All Non-Private Apps A-Z (Full Color) */}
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
                          className="flex-1 flex items-center gap-3 text-left active:scale-[0.98] transition-transform"
                        >
                          <AppIconTile app={app} shapeClass={shapeClass} sizeClass="w-9 h-9" />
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
                        Pin shortcut via PinActivity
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

            {/* SCREEN: WELCOME TO FLUIX */}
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
                  className="mt-8 px-5 py-2.5 rounded-xl bg-white text-black text-xs font-semibold hover:bg-neutral-200 active:scale-95 transition-all"
                >
                  Continue
                </button>
              </div>
            )}

            {/* SCREEN: LOADING */}
            {screen === 'settings_loading' && (
              <div className="flex-1 bg-black flex flex-col items-center justify-center p-6">
                <div className="w-7 h-7 rounded-full border-2 border-white/20 border-t-white animate-spin" />
                <p className="mt-4 text-xs text-neutral-400">Preparing Fluix...</p>
              </div>
            )}

            {/* SCREEN: FLUIX SETTINGS APP (MAIN MENU -> FEATURE SUB-SCREENS) */}
            {screen === 'settings' && (
              <div className="flex-1 bg-black flex flex-col overflow-hidden">
                {/* Persistent Top Bar */}
                <div className="flex items-center justify-between px-4 py-3 border-b border-white/10 shrink-0">
                  {settingsRoute === 'menu' ? (
                    <div className="flex items-center gap-2.5">
                      <FluixAppIcon size="sm" />
                      <div>
                        <h3 className="text-base font-display font-bold leading-tight">Fluix</h3>
                        <p className="text-[11px] text-neutral-400">Main Menu</p>
                      </div>
                    </div>
                  ) : (
                    <button
                      type="button"
                      onClick={() => setSettingsRoute('menu')}
                      className="flex items-center gap-2 text-xs font-semibold text-white hover:opacity-80"
                    >
                      <ArrowLeft className="w-4 h-4" />
                      <span>
                        {settingsRoute === 'launcher'
                          ? 'Home & Launcher'
                          : settingsRoute === 'pinning'
                          ? 'Shortcut Pinning'
                          : settingsRoute === 'look'
                          ? 'Look & Motion'
                          : settingsRoute === 'private'
                          ? 'Private Apps'
                          : 'Backup & Updates'}
                      </span>
                    </button>
                  )}

                  {prefs.isDefaultLauncher && (
                    <button
                      type="button"
                      onClick={() => setScreen('home')}
                      className="px-2.5 py-1.5 rounded-lg bg-white/10 text-[11px] text-white hover:bg-white/15 active:scale-95 transition-all"
                    >
                      Home
                    </button>
                  )}
                </div>

                {/* Animated Menu / Sub-Screen Body */}
                <div
                  key={settingsRoute}
                  className="flex-1 overflow-y-auto no-scrollbar p-4 space-y-2.5"
                  style={{
                    animation: `fadeIn ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  {settingsRoute === 'menu' && (
                    <>
                      {[
                        {
                          id: 'launcher' as SettingsRoute,
                          icon: <Home className="w-4 h-4" style={{ color: accentHex }} />,
                          title: 'Home & Launcher',
                          sub: prefs.isDefaultLauncher
                            ? 'Active as default Home app'
                            : 'Tap to set Fluix as default Home',
                        },
                        {
                          id: 'pinning' as SettingsRoute,
                          icon: <Pin className="w-4 h-4" style={{ color: accentHex }} />,
                          title: 'Shortcut Pinning',
                          sub: prefs.shortcutPinningEnabled
                            ? `Enabled · ${prefs.pinnedShortcuts.length} pinned`
                            : 'Disabled · Tap to turn on',
                        },
                        {
                          id: 'look' as SettingsRoute,
                          icon: <Sliders className="w-4 h-4" style={{ color: accentHex }} />,
                          title: 'Look & Motion',
                          sub: `${prefs.animStyle} animations · ${prefs.iconShape} icons`,
                        },
                        {
                          id: 'private' as SettingsRoute,
                          icon: <Lock className="w-4 h-4" style={{ color: accentHex }} />,
                          title: 'Private Apps',
                          sub: `${prefs.privatePackages.length} hidden · Biometric vault`,
                        },
                        {
                          id: 'backup' as SettingsRoute,
                          icon: <Download className="w-4 h-4" style={{ color: accentHex }} />,
                          title: 'Backup & Updates',
                          sub: 'Build #42 · Export JSON & OTA',
                        },
                      ].map((item) => (
                        <button
                          key={item.id}
                          type="button"
                          onClick={() => setSettingsRoute(item.id)}
                          className="w-full flex items-center gap-3 p-3.5 rounded-2xl bg-[#141417] border border-white/10 hover:bg-[#1b1b20] active:scale-[0.98] transition-all text-left"
                        >
                          <div className="w-9 h-9 rounded-xl bg-white/[0.06] flex items-center justify-center shrink-0">
                            {item.icon}
                          </div>
                          <div className="flex-1 min-w-0">
                            <p className="text-xs font-semibold text-white">{item.title}</p>
                            <p className="text-[11px] text-neutral-400 truncate">{item.sub}</p>
                          </div>
                          <ChevronRight className="w-4 h-4 text-neutral-500 shrink-0" />
                        </button>
                      ))}
                    </>
                  )}

                  {settingsRoute === 'launcher' && (
                    <div className="rounded-2xl bg-[#141417] border border-white/10 p-4 space-y-3">
                      <p className="text-xs font-semibold text-white">Default Home App</p>
                      <p className="text-[11px] text-neutral-400 leading-relaxed">
                        {prefs.isDefaultLauncher
                          ? 'Fluix is active as your default Home app. Swipe up on the home wallpaper or type in the search bar to open your full-color app drawer.'
                          : 'Set Fluix as your default Home app so your Home button opens the clean wallpaper canvas and enables shortcut pinning.'}
                      </p>
                      <button
                        type="button"
                        onClick={() =>
                          setPrefs((p) => ({ ...p, isDefaultLauncher: !p.isDefaultLauncher }))
                        }
                        className="w-full py-2.5 rounded-xl text-xs font-semibold text-black active:scale-95 transition-transform"
                        style={{ backgroundColor: prefs.isDefaultLauncher ? accentHex : '#E4E4E7' }}
                      >
                        {prefs.isDefaultLauncher ? 'Default launcher: Fluix (toggle)' : 'Set as default launcher'}
                      </button>
                      {prefs.isDefaultLauncher && (
                        <button
                          type="button"
                          onClick={() => setScreen('home')}
                          className="w-full py-2 rounded-xl border border-white/15 text-xs text-white hover:bg-white/10"
                        >
                          Go to Home screen
                        </button>
                      )}
                    </div>
                  )}

                  {settingsRoute === 'pinning' && (
                    <div className="rounded-2xl bg-[#141417] border border-white/10 p-4 space-y-3">
                      <div className="flex items-center justify-between gap-2">
                        <div>
                          <p className="text-xs font-semibold text-white">Enable shortcut pinning</p>
                          <p className="text-[11px] text-neutral-400">Accept icon-changer &amp; app shortcuts</p>
                        </div>
                        <button
                          type="button"
                          onClick={() =>
                            setPrefs((p) => ({
                              ...p,
                              shortcutPinningEnabled: !p.shortcutPinningEnabled,
                            }))
                          }
                          className={`px-2.5 py-1 rounded-lg text-[11px] font-medium transition-colors ${
                            prefs.shortcutPinningEnabled
                              ? 'bg-white text-black'
                              : 'bg-neutral-800 text-neutral-400'
                          }`}
                        >
                          {prefs.shortcutPinningEnabled ? 'On' : 'Off'}
                        </button>
                      </div>

                      <div className="pt-2 border-t border-white/10 space-y-2">
                        <p className="text-[11px] text-neutral-400">
                          Pinned on Home ({prefs.pinnedShortcuts.length})
                        </p>
                        {prefs.pinnedShortcuts.length === 0 ? (
                          <p className="text-[11px] text-neutral-500 p-2.5 rounded-xl bg-white/[0.04]">
                            No shortcuts pinned yet. Tap "Send Pin Request" on the right or pin from an icon changer.
                          </p>
                        ) : (
                          prefs.pinnedShortcuts.map((pin) => (
                            <div
                              key={pin.id}
                              className="flex items-center justify-between px-3 py-2 rounded-xl bg-white/[0.05]"
                            >
                              <div className="min-w-0">
                                <p className="text-xs text-white truncate">{pin.shortcutId}</p>
                                <p className="text-[10px] text-neutral-400 truncate">{pin.packageName}</p>
                              </div>
                              <button
                                type="button"
                                onClick={() => removePin(pin.id)}
                                className="p-1 text-neutral-400 hover:text-white"
                              >
                                <X className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          ))
                        )}
                      </div>
                    </div>
                  )}

                  {settingsRoute === 'look' && (
                    <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-3">
                      <p className="text-xs font-semibold text-white">Look &amp; Motion</p>

                      <div className="flex gap-1.5">
                        {(['fluid', 'soft', 'sharp', 'bounce'] as AnimationStyle[]).map((st) => {
                          const active = prefs.animStyle === st;
                          return (
                            <button
                              key={st}
                              type="button"
                              onClick={() => setPrefs((p) => ({ ...p, animStyle: st }))}
                              className="flex-1 py-1.5 rounded-lg text-[11px] font-medium transition-all active:scale-95"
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

                      <div className="flex gap-1.5 pt-1">
                        {(['circle', 'squircle', 'square'] as IconShape[]).map((sh) => {
                          const active = prefs.iconShape === sh;
                          return (
                            <button
                              key={sh}
                              type="button"
                              onClick={() => setPrefs((p) => ({ ...p, iconShape: sh }))}
                              className="flex-1 py-1.5 rounded-lg text-[11px] font-medium transition-all active:scale-95"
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
                  )}

                  {settingsRoute === 'private' && (
                    <div className="rounded-2xl bg-[#141417] border border-white/10 p-4 space-y-3">
                      <div className="flex items-center gap-2">
                        <Lock className="w-4 h-4" style={{ color: accentHex }} />
                        <p className="text-xs font-semibold text-white">
                          {prefs.privatePackages.length} hidden in Private
                        </p>
                      </div>
                      <p className="text-[11px] text-neutral-400 leading-relaxed">
                        Long-press any app inside your Home drawer to move it to Private. Hidden apps disappear from search until unlocked with biometrics and re-lock when the drawer closes.
                      </p>
                      {prefs.privatePackages.length > 0 && (
                        <button
                          type="button"
                          onClick={() => {
                            setPrefs((p) => ({ ...p, privatePackages: [] }));
                            setLaunchToast('All apps restored to drawer');
                          }}
                          className="w-full py-2 rounded-xl border border-white/15 text-xs text-white hover:bg-white/10"
                        >
                          Unhide all private apps
                        </button>
                      )}
                    </div>
                  )}

                  {settingsRoute === 'backup' && (
                    <>
                      <div className="rounded-2xl bg-[#141417] border border-white/10 p-3.5 space-y-2">
                        <p className="text-xs font-semibold text-white">Backup &amp; Restore</p>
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
                    </>
                  )}
                </div>
              </div>
            )}

            {/* SCREEN: WEB ACTIVITY */}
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
                    <h5 className="text-xs font-semibold text-white">Main Menu, Motion &amp; Pinning (v1.2)</h5>
                    <ul className="text-[11px] text-neutral-400 space-y-1.5 list-disc pl-4">
                      <li>Clean Main Menu hub in Fluix settings to reach every feature fast.</li>
                      <li>System-wide animations across screens, drawer, and quick settings.</li>
                      <li>Shortcut pinning enabled without Accessibility service permissions.</li>
                      <li>Full-color native app icons in the drawer and pinned shortcuts.</li>
                    </ul>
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

        {/* Navigation Controls beneath Device Frame */}
        <div className="mt-3 flex flex-wrap items-center justify-center gap-1.5">
          <button
            type="button"
            onClick={() => {
              setScreen('home');
              setDrawerOpen(true);
            }}
            className="px-3 py-1.5 rounded-lg bg-white border border-neutral-200 text-xs font-medium text-neutral-800 hover:bg-neutral-100 transition-colors"
          >
            Open Drawer
          </button>
          <button
            type="button"
            onClick={() => {
              setScreen('home');
              setDrawerOpen(false);
              setQuery('');
            }}
            className="px-3 py-1.5 rounded-lg bg-white border border-neutral-200 text-xs font-medium text-neutral-800 hover:bg-neutral-100 transition-colors"
          >
            Close Drawer
          </button>
          <button
            type="button"
            onClick={() => {
              if (screen === 'home') {
                setSettingsRoute('menu');
                setScreen('settings');
              } else {
                setScreen('home');
              }
            }}
            className="px-3 py-1.5 rounded-lg bg-neutral-900 text-xs font-medium text-white hover:bg-neutral-800 transition-colors"
          >
            {screen === 'home' ? 'Open Fluix Menu' : 'Back to Home'}
          </button>
        </div>
      </div>

      {/* Right Column: Live Environment & Preferences Workbench */}
      <div className="flex-1 w-full space-y-6">
        <div className="bg-white border border-neutral-200 rounded-2xl p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-display font-semibold text-neutral-950">
                Device Environment &amp; State
              </h2>
              <p className="text-sm text-neutral-500">
                Test untouched wallpapers, time-bucket suggestions, and external icon-changer shortcut pinning.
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
                Changes made inside the Fluix Main Menu or drawer update this JSON structure in real time.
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
              <span className="text-neutral-500 block">Shortcut Pinning</span>
              <span className="font-medium text-neutral-900 flex items-center gap-1 mt-0.5">
                <Pin className="w-3.5 h-3.5 text-neutral-700" />
                {prefs.shortcutPinningEnabled ? 'Enabled' : 'Disabled'}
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
                shortcutPinningEnabled: prefs.shortcutPinningEnabled,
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
