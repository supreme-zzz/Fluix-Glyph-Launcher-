import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bell,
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
  LayoutGrid,
  Lock,
  Mail,
  MapPin,
  MessageSquare,
  MoreHorizontal,
  Move,
  Music,
  Phone,
  Pin,
  PlusSquare,
  RefreshCw,
  Rocket,
  Search,
  Settings,
  Shield,
  Sliders,
  Sun,
  Terminal as TerminalIcon,
  Trash2,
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
  HomeGridItem,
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
type SettingsRoute = 'menu' | 'home_pins' | 'look' | 'others';

const HOME_COLS = 5;
const HOME_ROWS = 6;

const ACCENT_SWATCHES = [
  { name: 'Mono', hue: 210, sat: 0, color: '#FFFFFF' },
  { name: 'Cobalt', hue: 218, sat: 85, color: '#3B82F6' },
  { name: 'Emerald', hue: 156, sat: 78, color: '#10B981' },
  { name: 'Violet', hue: 262, sat: 80, color: '#8B5CF6' },
  { name: 'Amber', hue: 38, sat: 90, color: '#F59E0B' },
  { name: 'Rose', hue: 346, sat: 82, color: '#F43F5E' },
];

function findTopLeftSlot(
  items: HomeGridItem[],
  cols: number = HOME_COLS,
  rows: number = HOME_ROWS,
  page: number = 0
): { page: number; row: number; col: number } {
  const occupied = new Set(
    items.filter((i) => !i.isDock && i.page === page).map((i) => `${i.row},${i.col}`)
  );
  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      if (!occupied.has(`${r},${c}`)) {
        return { page, row: r, col: c };
      }
    }
  }
  return { page: page + 1, row: 0, col: 0 };
}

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
      return <Lock className={cls} />;
    case 'com.bank.mobile':
      return <Wallet className={cls} />;
    default:
      return <span className="text-[11px] font-semibold text-white">{monogram}</span>;
  }
}

const AppIconTile: React.FC<{
  packageName: string;
  monogram: string;
  accentHex: string;
  shapeClass: string;
  sizeClass?: string;
}> = ({ packageName, monogram, accentHex, shapeClass, sizeClass = 'w-10 h-10' }) => {
  if (packageName === 'com.fluix.launcher') {
    return (
      <div className={`${sizeClass} ${shapeClass} bg-white flex items-center justify-center shadow-sm shrink-0`}>
        <FourPointStar className="w-4 h-4" color="#000" />
      </div>
    );
  }
  return (
    <div
      className={`${sizeClass} ${shapeClass} flex items-center justify-center shadow-sm shrink-0`}
      style={{ backgroundColor: accentHex }}
    >
      {renderAppGlyph(packageName, monogram)}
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
  const [screen, setScreen] = useState<DeviceScreen>('settings');
  const [settingsRoute, setSettingsRoute] = useState<SettingsRoute>('menu');
  const [settingsVaultUnlocked, setSettingsVaultUnlocked] = useState(false);
  const [settingsPassInput, setSettingsPassInput] = useState('');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [drawerSearchOpen, setDrawerSearchOpen] = useState(false);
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
  const [updateStatus, setUpdateStatus] = useState<
    'idle' | 'checking' | 'uptodate' | 'available' | 'downloading' | 'ready'
  >('idle');
  const [downloadProgress, setDownloadProgress] = useState(0);
  const [motionTestToggle, setMotionTestToggle] = useState(false);
  const [contextApp, setContextApp] = useState<AndroidAppItem | null>(null);
  const [contextHomeItem, setContextHomeItem] = useState<HomeGridItem | null>(null);
  const [movingHomeItem, setMovingHomeItem] = useState<HomeGridItem | null>(null);
  const [currentPage, setCurrentPage] = useState(0);
  const [emptyMenuOpen, setEmptyMenuOpen] = useState(false);

  const dragStartY = useRef<number | null>(null);
  const drawerListRef = useRef<HTMLDivElement | null>(null);

  const accentHex = useMemo(
    () => hslToHex(prefs.accentHue, prefs.accentSaturation, 60),
    [prefs.accentHue, prefs.accentSaturation]
  );

  const motionSpec = useMemo(() => {
    if (prefs.lightweightMode || prefs.animStyle === 'sharp') {
      return { durationMs: 110, easing: 'cubic-bezier(0.2, 0, 0, 1)' };
    }
    const baseMs =
      prefs.animStyle === 'soft' ? 440 : prefs.animStyle === 'bounce' ? 430 : 300;
    const durationMs = Math.round(baseMs * prefs.animIntensity);
    const easing =
      prefs.animStyle === 'bounce'
        ? 'cubic-bezier(0.34, 1.45, 0.64, 1)'
        : prefs.animStyle === 'soft'
        ? 'cubic-bezier(0.18, 1, 0.32, 1)'
        : 'cubic-bezier(0.22, 1, 0.36, 1)';
    return { durationMs, easing };
  }, [prefs.animIntensity, prefs.animStyle, prefs.lightweightMode]);

  useEffect(() => {
    if (!drawerOpen) {
      setPrivateUnlocked(false);
      setContextApp(null);
      setDrawerSearchOpen(false);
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
    const hidden = new Set(prefs.hiddenPackages);
    return apps.filter((a) => !priv.has(a.packageName) && !hidden.has(a.packageName));
  }, [apps, prefs.privatePackages, prefs.hiddenPackages]);

  const privateApps = useMemo(() => {
    const priv = new Set(prefs.privatePackages);
    return apps.filter((a) => priv.has(a.packageName));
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
      .slice(0, 5);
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

  const addAppToHomeTopLeft = (app: AndroidAppItem) => {
    const existing = prefs.homeItems.find(
      (item) => !item.isDock && item.type === 'app' && item.packageName === app.packageName
    );
    if (existing) {
      setPrefs((prev) => ({
        ...prev,
        homeItems: prev.homeItems.filter((i) => i.id !== existing.id),
      }));
      setLaunchToast(`Removed ${app.label} from Home`);
    } else {
      setPrefs((prev) => {
        const slot = findTopLeftSlot(prev.homeItems, prev.homeCols, prev.homeRows, currentPage);
        const newItem: HomeGridItem = {
          id: `app:${app.packageName}`,
          type: 'app',
          packageName: app.packageName,
          label: app.label,
          iconKey: app.monogram,
          customTint: app.accentHex,
          page: slot.page,
          row: slot.row,
          col: slot.col,
          colSpan: 1,
          rowSpan: 1,
          isDock: false,
        };
        return {
          ...prev,
          homeItems: [...prev.homeItems, newItem],
        };
      });
      setLaunchToast(`Added ${app.label} to top-left open slot`);
    }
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
      shortcutId: `${app.label} (Glyph)`,
      label: app.label,
      iconKey: app.monogram,
      customTint: app.accentHex,
    });
  };

  const acceptPinRequest = () => {
    if (!pendingPinRequest) return;
    setPrefs((prev) => {
      const slot = findTopLeftSlot(prev.homeItems, prev.homeCols, prev.homeRows, currentPage);
      const gridItem: HomeGridItem = {
        id: `shortcut:${pendingPinRequest.id}`,
        type: 'shortcut',
        packageName: pendingPinRequest.packageName,
        shortcutId: pendingPinRequest.shortcutId,
        label: pendingPinRequest.label,
        iconKey: pendingPinRequest.iconKey,
        customTint: pendingPinRequest.customTint,
        page: slot.page,
        row: slot.row,
        col: slot.col,
        colSpan: 1,
        rowSpan: 1,
        isDock: false,
      };
      return {
        ...prev,
        homeItems: [...prev.homeItems, gridItem],
        pinnedShortcuts: [...prev.pinnedShortcuts, pendingPinRequest],
      };
    });
    setPendingPinRequest(null);
    setLaunchToast('Added to top-leftmost spot on Home');
  };

  const moveHomeItemTo = (itemId: string, row: number, col: number) => {
    setPrefs((prev) => {
      const moving = prev.homeItems.find((i) => i.id === itemId);
      if (!moving) return prev;
      const occupant = prev.homeItems.find(
        (i) => i.row === row && i.col === col && i.id !== itemId
      );
      return {
        ...prev,
        homeItems: prev.homeItems.map((i) => {
          if (i.id === itemId) return { ...i, row, col };
          if (occupant && i.id === occupant.id) {
            return { ...i, row: moving.row, col: moving.col };
          }
          return i;
        }),
      };
    });
    setMovingHomeItem(null);
    setLaunchToast(`Moved to Row ${row + 1}, Col ${col + 1}`);
  };

  const removeHomeItem = (itemId: string) => {
    setPrefs((prev) => ({
      ...prev,
      homeItems: prev.homeItems.filter((i) => i.id !== itemId),
      pinnedShortcuts: prev.pinnedShortcuts.filter((p) => `shortcut:${p.id}` !== itemId),
    }));
    setContextHomeItem(null);
    setLaunchToast('Removed from Home');
  };

  const handleCanvasPointerDown = (e: React.PointerEvent) => {
    dragStartY.current = e.clientY;
  };

  const handleCanvasPointerUp = (e: React.PointerEvent) => {
    if (dragStartY.current === null) return;
    const dy = e.clientY - dragStartY.current;
    dragStartY.current = null;

    if (dy < -44 && !drawerOpen && !movingHomeItem) {
      setDrawerSearchOpen(false);
      setDrawerOpen(true);
      return;
    }
    if (dy > 44 && drawerOpen) {
      const scrollTop = drawerListRef.current?.scrollTop ?? 0;
      if (scrollTop <= 2) {
        setDrawerOpen(false);
        setDrawerSearchOpen(false);
        setQuery('');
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

                {/* Clean Wallpaper Top Bar (No search bar on Home) */}
                {!drawerOpen && (
                  <div className="relative z-20 flex items-center justify-end px-4 pt-2">
                    <button
                      type="button"
                      onClick={() => setQuickSettingsOpen((v) => !v)}
                      className="w-8 h-8 rounded-full bg-black/30 backdrop-blur-md flex items-center justify-center text-white/90 hover:bg-black/50 transition-colors"
                      aria-label="Quick settings"
                    >
                      <MoreHorizontal className="w-4 h-4" />
                    </button>
                  </div>
                )}

                {/* Animated Quick Settings Popover */}
                <div
                  className="absolute right-4 top-12 w-52 rounded-2xl bg-neutral-900/95 border border-white/15 shadow-2xl p-1.5 z-30 backdrop-blur-xl origin-top-right"
                  style={{
                    opacity: quickSettingsOpen ? 1 : 0,
                    transform: quickSettingsOpen ? 'scale(1) translateY(0)' : 'scale(0.88) translateY(-8px)',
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

                {/* Multi-page Home Grid + Page Indicators + Dock */}
                <div
                  className="relative z-10 flex-1 flex flex-col justify-between px-2.5 pt-2 pb-3"
                  style={{
                    opacity: drawerOpen ? 0 : 1,
                    transform: drawerOpen ? 'scale(0.92)' : 'scale(1)',
                    pointerEvents: drawerOpen ? 'none' : 'auto',
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  <div className="space-y-1 flex-1 flex flex-col justify-between">
                      {movingHomeItem && (
                        <div className="mx-1 mb-1 px-3 py-1.5 rounded-xl bg-neutral-900/90 border border-white/15 flex items-center justify-between text-[11px]">
                          <span>Tap a spot for {movingHomeItem.label}</span>
                          <button
                            type="button"
                            onClick={() => setMovingHomeItem(null)}
                            className="font-semibold"
                            style={{ color: accentHex }}
                          >
                            Done
                          </button>
                        </div>
                      )}

                      <div
                        className="grid gap-1"
                        style={{ gridTemplateColumns: `repeat(${prefs.homeCols}, minmax(0, 1fr))` }}
                      >
                        {Array.from({ length: prefs.homeRows * prefs.homeCols }).map((_, idx) => {
                          const r = Math.floor(idx / prefs.homeCols);
                          const c = idx % prefs.homeCols;
                          const item = prefs.homeItems.find(
                            (i) => !i.isDock && i.page === currentPage && i.row === r && i.col === c
                          );
                          const isSelectedMove = movingHomeItem?.id === item?.id;
                          return (
                            <div
                              key={`${r}-${c}`}
                              onClick={() => {
                                if (movingHomeItem) {
                                  moveHomeItemTo(movingHomeItem.id, r, c);
                                } else if (item) {
                                  setLaunchToast(`Opened ${item.label}`);
                                }
                              }}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                if (item) setContextHomeItem(item);
                                else setEmptyMenuOpen(true);
                              }}
                              title={item ? 'Right-click for item actions' : 'Right-click for Home options'}
                              className={`h-[62px] rounded-xl flex flex-col items-center justify-start pt-1 px-0.5 transition-all ${
                                movingHomeItem
                                  ? 'border border-dashed cursor-pointer hover:bg-white/10'
                                  : item
                                  ? 'cursor-pointer active:scale-90'
                                  : ''
                              }`}
                              style={{
                                borderColor: isSelectedMove
                                  ? accentHex
                                  : movingHomeItem
                                  ? 'rgba(255,255,255,0.22)'
                                  : 'transparent',
                              }}
                            >
                              {item && (
                                <>
                                  <div className="relative">
                                    <AppIconTile
                                      packageName={item.packageName}
                                      monogram={item.iconKey}
                                      accentHex={item.customTint || '#3B82F6'}
                                      shapeClass={shapeClass}
                                      sizeClass="w-10 h-10"
                                    />
                                    {prefs.notificationBadgesEnabled &&
                                      item.packageName === 'com.google.android.gm' && (
                                        <span
                                          className="absolute -top-0.5 -right-0.5 w-3 h-3 rounded-full border border-black"
                                          style={{ backgroundColor: accentHex }}
                                        />
                                      )}
                                  </div>
                                  <span className="mt-0.5 text-[10px] text-white/95 truncate max-w-[54px] drop-shadow">
                                    {item.label}
                                  </span>
                                </>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    </div>

                    <div className="space-y-1.5 pt-1">
                      {prefs.homePageCount > 1 && (
                        <div className="flex items-center justify-center gap-1.5">
                          {Array.from({ length: prefs.homePageCount }).map((_, pIdx) => (
                            <button
                              key={pIdx}
                              type="button"
                              onClick={() => setCurrentPage(pIdx)}
                              className="h-1.5 rounded-full transition-all"
                              style={{
                                width: currentPage === pIdx ? 16 : 6,
                                backgroundColor:
                                  currentPage === pIdx ? accentHex : 'rgba(255,255,255,0.35)',
                              }}
                              aria-label={`Page ${pIdx + 1}`}
                            />
                          ))}
                        </div>
                      )}

                      <div className="flex justify-center">
                        <button
                          type="button"
                          onClick={() => setDrawerOpen(true)}
                          className="inline-flex items-center gap-1 px-3 py-1 rounded-full bg-black/45 border border-white/15 text-[11px] text-white/90 hover:bg-black/65 active:scale-95 transition-all"
                        >
                          <ChevronUp className="w-3 h-3" style={{ color: accentHex }} />
                          Apps
                        </button>
                      </div>

                      {prefs.dockEnabled && (
                        <div
                          className="grid gap-1 px-1.5 py-2 rounded-2xl bg-black/45 border border-white/15 backdrop-blur-md"
                          style={{ gridTemplateColumns: `repeat(${prefs.homeCols}, minmax(0, 1fr))` }}
                        >
                          {Array.from({ length: prefs.homeCols }).map((_, cIdx) => {
                            const dockItem = prefs.homeItems.find((i) => i.isDock && i.col === cIdx);
                            return (
                              <div
                                key={`dock-${cIdx}`}
                                onClick={() => dockItem && setLaunchToast(`Opened ${dockItem.label}`)}
                                onContextMenu={(e) => {
                                  e.preventDefault();
                                  if (dockItem) setContextHomeItem(dockItem);
                                  else setEmptyMenuOpen(true);
                                }}
                                className="h-11 flex items-center justify-center cursor-pointer active:scale-90 transition-transform"
                              >
                                {dockItem && (
                                  <div className="relative">
                                    <AppIconTile
                                      packageName={dockItem.packageName}
                                      monogram={dockItem.iconKey}
                                      accentHex={dockItem.customTint || '#3B82F6'}
                                      shapeClass={shapeClass}
                                      sizeClass="w-10 h-10"
                                    />
                                    {prefs.notificationBadgesEnabled &&
                                      dockItem.packageName === 'com.google.android.apps.messaging' && (
                                        <span
                                          className="absolute -top-0.5 -right-0.5 w-3 h-3 rounded-full border border-black"
                                          style={{ backgroundColor: accentHex }}
                                        />
                                      )}
                                  </div>
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}
                  </div>
                </div>

                {/* Animated 5-Column App Drawer (Swipe down to close + optional search) */}
                <div
                  className="absolute inset-0 z-10 flex flex-col"
                  style={{
                    opacity: drawerOpen ? 1 : 0,
                    transform: drawerOpen ? 'translateY(0px) scale(1)' : 'translateY(48px) scale(0.93)',
                    pointerEvents: drawerOpen ? 'auto' : 'none',
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  {/* Swipe-down handle + Drawer Header */}
                  <div className="px-4 pt-2 pb-2 shrink-0 flex flex-col items-center">
                    <div className="w-9 h-1 rounded-full bg-white/30 mb-2" />
                    <div className="w-full flex items-center justify-between">
                      <span className="text-sm font-bold text-white">Apps</span>
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            setDrawerSearchOpen((v) => {
                              if (v) setQuery('');
                              return !v;
                            });
                          }}
                          className="p-1.5 rounded-lg hover:bg-white/10 transition-colors"
                          style={{ color: drawerSearchOpen ? accentHex : 'rgba(255,255,255,0.85)' }}
                          aria-label="Toggle drawer search"
                        >
                          {drawerSearchOpen ? <X className="w-4 h-4" /> : <Search className="w-4 h-4" />}
                        </button>
                        <button
                          type="button"
                          onClick={() => setQuickSettingsOpen((v) => !v)}
                          className="p-1.5 rounded-lg text-white/85 hover:text-white hover:bg-white/10 transition-colors"
                          aria-label="Quick settings"
                        >
                          <MoreHorizontal className="w-4 h-4" />
                        </button>
                      </div>
                    </div>

                    {drawerSearchOpen && (
                      <div
                        className="w-full mt-2 flex items-center gap-2 px-3 py-1.5 rounded-xl bg-[#1A1A22]"
                        style={{ border: `1px solid ${accentHex}55` }}
                      >
                        <Search className="w-3.5 h-3.5 shrink-0" style={{ color: accentHex }} />
                        <input
                          type="text"
                          value={query}
                          onChange={(e) => setQuery(e.target.value)}
                          onKeyDown={(e) => {
                            if (e.key === 'Enter') {
                              const first = filteredPublicApps[0];
                              if (first) launchApp(first);
                              else if (query.trim()) setLaunchToast(`Google search: "${query.trim()}"`);
                            } else if (e.key === 'Escape') {
                              setQuery('');
                              setDrawerSearchOpen(false);
                            }
                          }}
                          placeholder="Filter apps, contacts, web..."
                          className="w-full bg-transparent text-xs text-white placeholder:text-neutral-400 focus:outline-none"
                        />
                        {query && (
                          <button
                            type="button"
                            onClick={() => setQuery('')}
                            className="p-0.5 text-neutral-400 hover:text-white"
                          >
                            <X className="w-3 h-3" />
                          </button>
                        )}
                      </div>
                    )}
                  </div>

                  <div
                    ref={drawerListRef}
                    className="flex-1 px-3 pb-5 overflow-y-auto no-scrollbar"
                  >
                  {!query.trim() && (
                    <div className="mb-3.5">
                      <div className="flex items-center justify-between mb-1.5 px-1">
                        <span className="text-[11px] font-medium text-neutral-400">
                          Suggestions · {TIME_BUCKETS.find((b) => b.id === timeBucket)?.label}
                        </span>
                      </div>
                      <div className="grid grid-cols-5 gap-1">
                        {smartSuggestions.map((app) => (
                          <button
                            key={`sug-${app.packageName}`}
                            type="button"
                            onClick={() => launchApp(app)}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              setContextApp(app);
                            }}
                            className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all"
                          >
                            <AppIconTile
                              packageName={app.packageName}
                              monogram={app.monogram}
                              accentHex={app.accentHex}
                              shapeClass={shapeClass}
                              sizeClass="w-10 h-10"
                            />
                            <span className="text-[10px] text-white/90 truncate max-w-[54px]">
                              {app.label}
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Private Apps Row */}
                  <div className="mb-3 px-1">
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
                      <div className="mt-2 grid grid-cols-5 gap-1">
                        {filteredPrivateApps.length === 0 ? (
                          <p className="col-span-5 text-[11px] text-neutral-500 px-2 py-2">
                            No private apps match.
                          </p>
                        ) : (
                          filteredPrivateApps.map((app) => (
                            <button
                              key={`priv-${app.packageName}`}
                              type="button"
                              onClick={() => launchApp(app)}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                setContextApp(app);
                              }}
                              className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all"
                            >
                              <AppIconTile
                                packageName={app.packageName}
                                monogram={app.monogram}
                                accentHex={app.accentHex}
                                shapeClass={shapeClass}
                                sizeClass="w-10 h-10"
                              />
                              <span className="text-[10px] text-white/90 truncate max-w-[54px]">
                                {app.label}
                              </span>
                            </button>
                          ))
                        )}
                      </div>
                    )}
                  </div>

                  {/* All Non-Private Apps (Standard order or Categories — never forced A-Z) */}
                  {prefs.drawerGrouping === 'categories' && !query.trim() ? (
                    <div className="space-y-3">
                      {Array.from(new Set(filteredPublicApps.map((a) => a.category))).map((cat) => (
                        <div key={cat}>
                          <p className="text-[11px] font-bold px-1 mb-1" style={{ color: accentHex }}>
                            {cat}
                          </p>
                          <div className="grid grid-cols-5 gap-1">
                            {filteredPublicApps
                              .filter((a) => a.category === cat)
                              .map((app) => (
                                <button
                                  key={app.packageName}
                                  type="button"
                                  onClick={() => launchApp(app)}
                                  onContextMenu={(e) => {
                                    e.preventDefault();
                                    setContextApp(app);
                                  }}
                                  title="Right-click to Add to Home / Move to Private"
                                  className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all"
                                >
                                  <AppIconTile
                                    packageName={app.packageName}
                                    monogram={app.monogram}
                                    accentHex={app.accentHex}
                                    shapeClass={shapeClass}
                                    sizeClass="w-10 h-10"
                                  />
                                  <span className="text-[10px] text-white/90 truncate max-w-[54px]">
                                    {app.label}
                                  </span>
                                </button>
                              ))}
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="grid grid-cols-5 gap-1">
                      {filteredPublicApps.map((app) => (
                        <button
                          key={app.packageName}
                          type="button"
                          onClick={() => launchApp(app)}
                          onContextMenu={(e) => {
                            e.preventDefault();
                            setContextApp(app);
                          }}
                          title="Right-click to Add to Home / Move to Private"
                          className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all"
                        >
                          <AppIconTile
                            packageName={app.packageName}
                            monogram={app.monogram}
                            accentHex={app.accentHex}
                            shapeClass={shapeClass}
                            sizeClass="w-10 h-10"
                          />
                          <span className="text-[10px] text-white/90 truncate max-w-[54px]">
                            {app.label}
                          </span>
                        </button>
                      ))}
                    </div>
                  )}

                  {query.trim() && filteredPublicApps.length === 0 && (
                    <button
                      type="button"
                      onClick={() => setLaunchToast(`Google search: "${query.trim()}"`)}
                      className="w-full mt-3 flex items-center gap-2.5 px-3 py-3 rounded-xl bg-white/10 text-xs font-medium hover:bg-white/15 transition-colors"
                      style={{ color: accentHex }}
                    >
                      <Globe className="w-4 h-4" />
                      Search Google for "{query.trim()}"
                    </button>
                  )}
                  </div>
                </div>

                {/* Drawer App Long-Press Bottom Sheet (Add to Home / Private / PinActivity) */}
                {contextApp && (
                  <div
                    onClick={() => setContextApp(null)}
                    className="absolute inset-0 z-30 bg-black/65 backdrop-blur-sm flex items-end"
                  >
                    <div
                      onClick={(e) => e.stopPropagation()}
                      className="w-full rounded-t-[26px] bg-[#16161B] border-t border-white/15 p-5 space-y-3"
                    >
                      <div className="w-9 h-1 rounded-full bg-white/20 mx-auto" />
                      <div className="flex flex-col items-center text-center pt-1">
                        <AppIconTile
                          packageName={contextApp.packageName}
                          monogram={contextApp.monogram}
                          accentHex={contextApp.accentHex}
                          shapeClass={shapeClass}
                          sizeClass="w-14 h-14"
                        />
                        <p className="text-sm font-bold text-white mt-2">{contextApp.label}</p>
                        <p className="text-[10px] text-neutral-400">{contextApp.packageName}</p>
                      </div>

                      <button
                        type="button"
                        onClick={() => addAppToHomeTopLeft(contextApp)}
                        className="w-full py-2.5 rounded-full text-xs font-bold text-black flex items-center justify-center gap-2"
                        style={{ backgroundColor: accentHex }}
                      >
                        <PlusSquare className="w-3.5 h-3.5" />
                        {prefs.homeItems.some((i) => i.type === 'app' && i.packageName === contextApp.packageName)
                          ? 'Remove from Home screen'
                          : 'Add to Home screen'}
                      </button>

                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() => togglePrivatePackage(contextApp.packageName)}
                          className="flex-1 py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                        >
                          <Lock className="w-3.5 h-3.5" />
                          {prefs.privatePackages.includes(contextApp.packageName) ? 'Unhide' : 'Private'}
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            const target = contextApp;
                            setContextApp(null);
                            setDrawerOpen(false);
                            simulateExternalPinRequest(target);
                          }}
                          className="flex-1 py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                        >
                          <ExternalLink className="w-3.5 h-3.5" />
                          Pin Sheet
                        </button>
                      </div>
                    </div>
                  </div>
                )}

                {/* Home Item Long-Press Bottom Sheet (Move / Remove) */}
                {contextHomeItem && (
                  <div
                    onClick={() => setContextHomeItem(null)}
                    className="absolute inset-0 z-30 bg-black/65 backdrop-blur-sm flex items-end"
                  >
                    <div
                      onClick={(e) => e.stopPropagation()}
                      className="w-full rounded-t-[26px] bg-[#16161B] border-t border-white/15 p-5 space-y-3"
                    >
                      <div className="w-9 h-1 rounded-full bg-white/20 mx-auto" />
                      <div className="flex flex-col items-center text-center pt-1">
                        <AppIconTile
                          packageName={contextHomeItem.packageName}
                          monogram={contextHomeItem.iconKey}
                          accentHex={contextHomeItem.customTint || '#3B82F6'}
                          shapeClass={shapeClass}
                          sizeClass="w-14 h-14"
                        />
                        <p className="text-sm font-bold text-white mt-2">{contextHomeItem.label}</p>
                        <p className="text-[11px] text-neutral-400">
                          Row {contextHomeItem.row + 1}, Col {contextHomeItem.col + 1}
                        </p>
                      </div>
                      <div className="flex gap-2 pt-1">
                        <button
                          type="button"
                          onClick={() => {
                            setMovingHomeItem(contextHomeItem);
                            setContextHomeItem(null);
                          }}
                          className="flex-1 py-2.5 rounded-full text-xs font-bold text-black flex items-center justify-center gap-1.5"
                          style={{ backgroundColor: accentHex }}
                        >
                          <Move className="w-3.5 h-3.5" />
                          Move
                        </button>
                        <button
                          type="button"
                          onClick={() => removeHomeItem(contextHomeItem.id)}
                          className="flex-1 py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                          Remove
                        </button>
                      </div>
                    </div>
                  </div>
                )}

                {/* Empty Space Long-Press Options */}
                {emptyMenuOpen && (
                  <div
                    onClick={() => setEmptyMenuOpen(false)}
                    className="absolute inset-0 z-30 bg-black/65 backdrop-blur-sm flex items-end"
                  >
                    <div
                      onClick={(e) => e.stopPropagation()}
                      className="w-full rounded-t-[26px] bg-[#16161B] border-t border-white/15 p-5 space-y-3"
                    >
                      <div className="w-9 h-1 rounded-full bg-white/20 mx-auto" />
                      <div className="flex items-center justify-between">
                        <div>
                          <p className="text-sm font-bold text-white">Home Options</p>
                          <p className="text-[11px] text-neutral-400">
                            Page {currentPage + 1} of {prefs.homePageCount}
                            {currentPage === prefs.defaultHomePage ? ' · Default' : ''}
                          </p>
                        </div>
                        {currentPage !== prefs.defaultHomePage && (
                          <button
                            type="button"
                            onClick={() => {
                              setPrefs((p) => ({ ...p, defaultHomePage: currentPage }));
                              setEmptyMenuOpen(false);
                              setLaunchToast(`Page ${currentPage + 1} set as default`);
                            }}
                            className="px-2.5 py-1 rounded-full bg-white/10 text-[11px] font-semibold"
                            style={{ color: accentHex }}
                          >
                            Set Default
                          </button>
                        )}
                      </div>
                      <div className="grid grid-cols-3 gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            setEmptyMenuOpen(false);
                            setWallpaper(wallpaper === 'alpine' ? 'concrete' : wallpaper === 'concrete' ? 'oled' : 'alpine');
                            setLaunchToast('Switched wallpaper');
                          }}
                          className="py-2.5 rounded-xl bg-white/[0.07] text-[11px] font-medium text-white"
                        >
                          Wallpaper
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setEmptyMenuOpen(false);
                            setPrefs((p) => ({
                              ...p,
                              homePageCount: Math.min(5, p.homePageCount + 1),
                            }));
                            setLaunchToast('Added Home page');
                          }}
                          className="py-2.5 rounded-xl bg-white/[0.07] text-[11px] font-medium text-white"
                        >
                          Add Page
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setEmptyMenuOpen(false);
                            setSettingsRoute('home_pins');
                            setScreen('settings');
                          }}
                          className="py-2.5 rounded-xl bg-white/[0.07] text-[11px] font-medium text-white"
                        >
                          Home Settings
                        </button>
                      </div>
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

                {/* Dynamic PinActivity Confirmation Bottom Sheet (Panel 4 look) */}
                {pendingPinRequest && (
                  <div
                    onClick={() => setPendingPinRequest(null)}
                    className="absolute inset-0 z-40 bg-black/60 backdrop-blur-[2px] flex items-end"
                  >
                    <div
                      onClick={(e) => e.stopPropagation()}
                      className="w-full rounded-t-[28px] bg-[#16161B] border-t border-white/15 px-5 pt-3 pb-6 flex flex-col items-center text-center"
                      style={{
                        animation: `fadeIn ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                      }}
                    >
                      <div className="w-9 h-1 rounded-full bg-white/20 mb-4" />
                      <h4 className="text-lg font-bold text-white">Fluix</h4>
                      <p className="text-[11px] text-neutral-400 mt-1 max-w-[240px]">
                        Adds to the top-leftmost available spot on your Home screen. Touch &amp; hold anytime to move or remove.
                      </p>

                      <div className="my-5">
                        <AppIconTile
                          packageName={pendingPinRequest.packageName}
                          monogram={pendingPinRequest.iconKey}
                          accentHex={pendingPinRequest.customTint || '#3B82F6'}
                          shapeClass={shapeClass}
                          sizeClass="w-16 h-16"
                        />
                      </div>

                      <p className="text-sm font-semibold text-white">{pendingPinRequest.shortcutId}</p>
                      <p className="text-[11px] text-neutral-400 mb-5">1 × 1</p>

                      <div className="w-full flex gap-2.5">
                        <button
                          type="button"
                          onClick={() => setPendingPinRequest(null)}
                          className="flex-1 py-3 rounded-full bg-[#272730] text-xs font-semibold text-white hover:bg-[#32323d]"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          onClick={acceptPinRequest}
                          className="flex-[1.5] py-3 rounded-full text-xs font-bold text-black"
                          style={{ backgroundColor: accentHex }}
                        >
                          Add to Home screen
                        </button>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* SCREEN: WELCOME TO FLUIX */}
            {screen === 'settings_welcome' && (
              <div className="relative flex-1 bg-[#050507] flex flex-col items-center justify-center p-6 text-center overflow-hidden">
                <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
                  <div className="w-52 h-52 rounded-full border border-white/[0.05]" />
                  <div className="absolute w-72 h-72 rounded-full border border-white/[0.04]" />
                </div>
                <div className="relative z-10 p-2 rounded-[22px] bg-[#09090D] border border-white/10">
                  <div className="flex items-center gap-2 p-1.5 rounded-[16px] bg-[#101016] border border-white/[0.08]">
                    <div
                      className="w-9 h-9 rounded-xl flex items-center justify-center"
                      style={{
                        backgroundColor: accentHex,
                        boxShadow: `0 8px 22px ${accentHex}99`,
                      }}
                    >
                      <FourPointStar className="w-4 h-4" color={prefs.accentSaturation <= 1 ? '#000' : '#fff'} />
                    </div>
                    <div className="h-9 px-2.5 rounded-xl bg-[#16161D] border border-white/[0.08] flex items-center gap-2">
                      <span className="w-1.5 h-1.5 rounded-full bg-white" />
                      <span className="flex flex-col gap-1">
                        <span className="w-5 h-1 rounded-full bg-neutral-300 block" />
                        <span className="w-3.5 h-1 rounded-full bg-neutral-600 block" />
                      </span>
                    </div>
                  </div>
                </div>
                <h3 className="relative z-10 mt-6 text-xl font-display font-bold text-white">Welcome to Fluix</h3>
                <p className="relative z-10 mt-1.5 text-xs text-neutral-400">Custom home &amp; widgets</p>
                <button
                  type="button"
                  onClick={() => setScreen('settings_loading')}
                  className="relative z-10 mt-8 px-6 py-2.5 rounded-full text-xs font-semibold hover:opacity-90 active:scale-95 transition-all"
                  style={{
                    backgroundColor: accentHex,
                    color: prefs.accentSaturation <= 1 ? '#000' : '#fff',
                  }}
                >
                  Continue
                </button>
              </div>
            )}

            {/* SCREEN: LOADING */}
            {screen === 'settings_loading' && (
              <div className="relative flex-1 bg-[#050507] flex flex-col items-center justify-center p-6 overflow-hidden">
                <div
                  className="w-7 h-7 rounded-full border-2 border-white/20 animate-spin"
                  style={{ borderTopColor: accentHex }}
                />
                <p className="mt-4 text-xs text-neutral-400">Preparing Fluix...</p>
              </div>
            )}

            {/* SCREEN: FLUIX SETTINGS APP (ORBITAL GLASS MAIN MENU -> SUB-SCREENS) */}
            {screen === 'settings' && (
              <div className="relative flex-1 bg-[#040406] flex flex-col overflow-hidden">
                {/* Cosmic Concentric Orbital & Metallic Frosted Backdrop */}
                <div className="pointer-events-none absolute inset-0 overflow-hidden">
                  <div className="absolute inset-0 bg-[radial-gradient(circle_at_50%_46%,rgba(22,22,28,0.65),rgba(4,4,6,1)_72%)]" />
                  <div className="absolute left-1/2 top-[46%] -translate-x-1/2 -translate-y-1/2 w-[180px] h-[180px] rounded-full border border-white/[0.06]" />
                  <div className="absolute left-1/2 top-[46%] -translate-x-1/2 -translate-y-1/2 w-[265px] h-[265px] rounded-full border border-white/[0.05]" />
                  <div className="absolute left-1/2 top-[46%] -translate-x-1/2 -translate-y-1/2 w-[360px] h-[360px] rounded-full border border-white/[0.04]" />
                  <div className="absolute left-1/2 top-[48%] -translate-x-1/2 -translate-y-1/2 w-[210px] h-[380px] rounded-[30px] border border-white/[0.05]" />
                  <div className="absolute -top-10 -left-10 w-28 h-28 rounded-[22px] bg-gradient-to-br from-white/15 to-white/[0.03] border border-white/15 backdrop-blur-sm" />
                  <div className="absolute -bottom-12 -right-8 w-24 h-32 rounded-[20px] bg-gradient-to-tl from-white/15 to-white/[0.03] border border-white/15 backdrop-blur-sm" />
                </div>

                {settingsRoute !== 'menu' && (
                  <div className="relative z-10 flex items-center justify-between px-4 py-3 border-b border-white/10 shrink-0 bg-black/40 backdrop-blur-md">
                    <button
                      type="button"
                      onClick={() => setSettingsRoute('menu')}
                      className="flex items-center gap-2 text-xs font-semibold text-white hover:opacity-80"
                    >
                      <ArrowLeft className="w-4 h-4" />
                      <span>
                        {settingsRoute === 'home_pins'
                          ? 'Home & Pins'
                          : settingsRoute === 'look'
                          ? 'Settings'
                          : 'Others'}
                      </span>
                    </button>
                    {prefs.isDefaultLauncher && (
                      <button
                        type="button"
                        onClick={() => setScreen('home')}
                        className="px-2.5 py-1 rounded-full bg-white/10 text-[11px] text-white"
                      >
                        Home
                      </button>
                    )}
                  </div>
                )}

                <div
                  key={settingsRoute}
                  className="relative z-10 flex-1 overflow-y-auto no-scrollbar px-4 py-3 space-y-2.5 flex flex-col"
                  style={{
                    animation: `fadeIn ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  {settingsRoute === 'menu' && (
                    <div className="my-auto flex flex-col items-center w-full py-2">
                      {/* Segmented Capsule Emblem */}
                      <div className="p-1.5 rounded-[22px] bg-[#0A0A0E] border border-white/[0.09]">
                        <div className="flex items-center gap-2 p-1.5 rounded-[16px] bg-[#101016] border border-white/[0.08]">
                          <div
                            className="w-9 h-9 rounded-[11px] flex items-center justify-center"
                            style={{
                              backgroundColor: accentHex,
                              boxShadow: `0 6px 20px ${accentHex}99`,
                            }}
                          >
                            <FourPointStar
                              className="w-4 h-4"
                              color={prefs.accentSaturation <= 1 ? '#000' : '#fff'}
                            />
                          </div>
                          <div className="h-9 px-2.5 rounded-[11px] bg-[#16161D] border border-white/[0.08] flex items-center gap-2">
                            <span className="w-1.5 h-1.5 rounded-full bg-white" />
                            <span className="flex flex-col gap-1">
                              <span className="w-5 h-1 rounded-full bg-neutral-200 block" />
                              <span className="w-3.5 h-[3px] rounded-full bg-neutral-600 block" />
                            </span>
                          </div>
                        </div>
                      </div>

                      <h3 className="text-[26px] leading-tight font-display font-bold text-white mt-3 tracking-tight">
                        Fluix
                      </h3>
                      <p className="text-[11px] text-neutral-400 mt-0.5 mb-5">
                        Custom home &amp; widgets
                      </p>

                      <div className="w-full space-y-2.5">
                        {/* Primary Glowing Accent Card */}
                        <button
                          type="button"
                          onClick={() => setSettingsRoute('home_pins')}
                          className="w-full flex items-center gap-3 px-3.5 py-3.5 rounded-[20px] border border-white/20 active:scale-[0.98] transition-all text-left"
                          style={{
                            background: `linear-gradient(135deg, ${accentHex}EB, ${accentHex})`,
                            boxShadow: `0 10px 28px ${accentHex}66`,
                            color: prefs.accentSaturation <= 1 ? '#000' : '#fff',
                          }}
                        >
                          <div
                            className="w-10 h-10 rounded-[12px] flex items-center justify-center shrink-0"
                            style={{
                              backgroundColor:
                                prefs.accentSaturation <= 1 ? 'rgba(0,0,0,0.12)' : 'rgba(255,255,255,0.22)',
                            }}
                          >
                            <PlusSquare className="w-4 h-4" />
                          </div>
                          <div className="flex-1 min-w-0">
                            <p className="text-[13px] font-bold">Customize</p>
                            <p className="text-[11px] opacity-85 truncate">
                              Pinning, grid &amp; widgets
                            </p>
                          </div>
                          <ChevronRight className="w-4 h-4 opacity-90 shrink-0" />
                        </button>

                        {/* 2-Column Bento Glass Cards */}
                        <div className="grid grid-cols-2 gap-2.5">
                          <button
                            type="button"
                            onClick={() => setSettingsRoute('look')}
                            className="p-3.5 rounded-[20px] bg-gradient-to-b from-[#1A1A20] to-[#0C0C10] border border-white/[0.11] hover:border-white/20 active:scale-[0.97] transition-all text-left"
                          >
                            <div className="flex items-center justify-between mb-3">
                              <Settings className="w-4 h-4 text-white" />
                              <ChevronRight className="w-3.5 h-3.5 text-neutral-500" />
                            </div>
                            <p className="text-[13px] font-semibold text-white">Settings</p>
                            <p className="text-[10.5px] text-neutral-400 truncate mt-0.5">
                              Motion &amp; look
                            </p>
                          </button>

                          <button
                            type="button"
                            onClick={() => setSettingsRoute('others')}
                            className="p-3.5 rounded-[20px] bg-gradient-to-b from-[#1A1A20] to-[#0C0C10] border border-white/[0.11] hover:border-white/20 active:scale-[0.97] transition-all text-left"
                          >
                            <div className="flex items-center justify-between mb-3">
                              <LayoutGrid className="w-4 h-4 text-white" />
                              <ChevronRight className="w-3.5 h-3.5 text-neutral-500" />
                            </div>
                            <p className="text-[13px] font-semibold text-white">Others</p>
                            <p className="text-[10.5px] text-neutral-400 truncate mt-0.5">
                              Vault &amp; updates
                            </p>
                          </button>
                        </div>

                        {/* Bottom Wide Launch Card */}
                        <button
                          type="button"
                          onClick={() => {
                            if (prefs.isDefaultLauncher) {
                              setScreen('home');
                            } else {
                              setPrefs((p) => ({ ...p, isDefaultLauncher: true }));
                              setScreen('home');
                            }
                          }}
                          className="w-full flex items-center gap-3 px-3.5 py-3 rounded-[20px] bg-gradient-to-b from-[#16161C] to-[#0B0B0E] border border-white/[0.11] hover:border-white/20 active:scale-[0.98] transition-all text-left"
                        >
                          <div className="w-9 h-9 rounded-[11px] bg-[#1F1F26] border border-white/[0.08] flex items-center justify-center shrink-0">
                            <Rocket className="w-4 h-4 text-white" />
                          </div>
                          <div className="flex-1 min-w-0">
                            <p className="text-[13px] font-semibold text-white">Launch</p>
                            <p className="text-[11px] text-neutral-400 truncate">
                              {prefs.isDefaultLauncher ? 'Launcher hub' : 'Set as default Home'}
                            </p>
                          </div>
                          <ChevronRight className="w-4 h-4 text-neutral-500 shrink-0" />
                        </button>
                      </div>

                      <p className="text-[10.5px] text-neutral-500 mt-4">
                        {prefs.homeItems.filter((i) => i.type !== 'widget').length} icons ·{' '}
                        {prefs.homeItems.filter((i) => i.type === 'widget').length} widgets saved
                      </p>
                    </div>
                  )}

                  {settingsRoute === 'home_pins' && (
                    <div className="space-y-2.5">
                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-3">
                        <p className="text-xs font-semibold text-white">Default Home App</p>
                        <p className="text-[11px] text-neutral-400 leading-relaxed">
                          {prefs.isDefaultLauncher
                            ? `Fluix is active as your default Home app (${prefs.homeCols}×${prefs.homeRows} grid, ${prefs.homePageCount} pages).`
                            : 'Set Fluix as your default Home app so Android enables shortcut & widget pinning.'}
                        </p>
                        <button
                          type="button"
                          onClick={() =>
                            setPrefs((p) => ({ ...p, isDefaultLauncher: !p.isDefaultLauncher }))
                          }
                          className="w-full py-2.5 rounded-full text-xs font-semibold active:scale-95 transition-transform"
                          style={{
                            backgroundColor: prefs.isDefaultLauncher ? accentHex : '#E4E4E7',
                            color: prefs.isDefaultLauncher && prefs.accentSaturation > 1 ? '#fff' : '#000',
                          }}
                        >
                          {prefs.isDefaultLauncher ? 'Default launcher: Fluix (toggle)' : 'Set as default launcher'}
                        </button>
                        {prefs.isDefaultLauncher && (
                          <button
                            type="button"
                            onClick={() => setScreen('home')}
                            className="w-full py-2 rounded-full border border-white/15 text-xs text-white hover:bg-white/10"
                          >
                            Go to Home screen
                          </button>
                        )}
                      </div>

                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-3">
                        <div className="flex items-center justify-between gap-2">
                          <div>
                            <p className="text-xs font-semibold text-white">Allow pinning to Home</p>
                            <p className="text-[11px] text-neutral-400">Accept shortcuts &amp; widgets</p>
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
                            Home Screen Items ({prefs.homeItems.length} / {HOME_COLS * HOME_ROWS})
                          </p>
                          {prefs.homeItems.length === 0 ? (
                            <p className="text-[11px] text-neutral-500 p-2.5 rounded-xl bg-white/[0.04]">
                              Empty Home grid. Right-click an app in the drawer or click "Send Pin Request" to add to the top-leftmost spot.
                            </p>
                          ) : (
                            prefs.homeItems.map((item) => (
                              <div
                                key={item.id}
                                className="flex items-center justify-between px-3 py-2 rounded-xl bg-white/[0.05]"
                              >
                                <div className="min-w-0">
                                  <p className="text-xs text-white truncate">{item.label}</p>
                                  <p className="text-[10px] text-neutral-400 truncate">
                                    {item.type.toUpperCase()} · Row {item.row + 1}, Col {item.col + 1}
                                  </p>
                                </div>
                                <button
                                  type="button"
                                  onClick={() => removeHomeItem(item.id)}
                                  className="p-1 text-neutral-400 hover:text-white"
                                >
                                  <X className="w-3.5 h-3.5" />
                                </button>
                              </div>
                            ))
                          )}
                        </div>
                      </div>

                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-2.5">
                        <p className="text-xs font-semibold text-white">Grid, Dock &amp; Badges</p>
                        <div className="flex gap-1.5">
                          {[4, 5, 6].map((c) => (
                            <button
                              key={c}
                              type="button"
                              onClick={() => setPrefs((p) => ({ ...p, homeCols: c }))}
                              className="flex-1 py-1.5 rounded-lg text-[11px] font-medium"
                              style={{
                                backgroundColor: prefs.homeCols === c ? accentHex : '#1E1E24',
                                color: prefs.homeCols === c && prefs.accentSaturation > 1 ? '#fff' : prefs.homeCols === c ? '#000' : '#E4E4E7',
                              }}
                            >
                              {c} cols
                            </button>
                          ))}
                        </div>
                        <div className="flex items-center justify-between pt-1">
                          <span className="text-[11px] text-neutral-200">Bottom Dock</span>
                          <button
                            type="button"
                            onClick={() => setPrefs((p) => ({ ...p, dockEnabled: !p.dockEnabled }))}
                            className={`px-2 py-0.5 rounded-md text-[11px] font-medium ${
                              prefs.dockEnabled ? 'bg-white text-black' : 'bg-neutral-800 text-neutral-400'
                            }`}
                          >
                            {prefs.dockEnabled ? 'On' : 'Off'}
                          </button>
                        </div>
                        <div className="flex items-center justify-between">
                          <span className="text-[11px] text-neutral-200">Notification Dots</span>
                          <button
                            type="button"
                            onClick={() =>
                              setPrefs((p) => ({
                                ...p,
                                notificationBadgesEnabled: !p.notificationBadgesEnabled,
                              }))
                            }
                            className={`px-2 py-0.5 rounded-md text-[11px] font-medium ${
                              prefs.notificationBadgesEnabled
                                ? 'bg-white text-black'
                                : 'bg-neutral-800 text-neutral-400'
                            }`}
                          >
                            {prefs.notificationBadgesEnabled ? 'On' : 'Off'}
                          </button>
                        </div>
                        <div className="pt-1 border-t border-white/10">
                          <span className="text-[10px] text-neutral-400 block mb-1.5">
                            App Drawer Grouping
                          </span>
                          <div className="flex gap-1.5">
                            {(['flat', 'categories'] as const).map((mode) => (
                              <button
                                key={mode}
                                type="button"
                                onClick={() => setPrefs((p) => ({ ...p, drawerGrouping: mode }))}
                                className="flex-1 py-1.5 rounded-lg text-[11px] font-medium"
                                style={{
                                  backgroundColor:
                                    prefs.drawerGrouping === mode ? accentHex : '#1E1E24',
                                  color: prefs.drawerGrouping === mode && prefs.accentSaturation > 1 ? '#fff' : prefs.drawerGrouping === mode ? '#000' : '#E4E4E7',
                                }}
                              >
                                {mode === 'flat' ? 'Standard' : 'Categories'}
                              </button>
                            ))}
                          </div>
                        </div>
                      </div>
                    </div>
                  )}

                  {settingsRoute === 'look' && (
                    <div className="rounded-[20px] bg-[#141418] border border-white/10 p-3.5 space-y-3">
                      <p className="text-xs font-semibold text-white">UI Accent Preset</p>
                      <div className="grid grid-cols-6 gap-1.5">
                        {ACCENT_SWATCHES.map((sw) => {
                          const selected =
                            (sw.sat === 0 && prefs.accentSaturation <= 1) ||
                            (sw.sat > 0 &&
                              prefs.accentSaturation > 1 &&
                              Math.abs(prefs.accentHue - sw.hue) < 12);
                          return (
                            <button
                              key={sw.name}
                              type="button"
                              onClick={() =>
                                setPrefs((p) => ({
                                  ...p,
                                  accentHue: sw.hue,
                                  accentSaturation: sw.sat,
                                }))
                              }
                              className="flex flex-col items-center gap-1"
                            >
                              <span
                                className={`w-7 h-7 rounded-full flex items-center justify-center border ${
                                  selected ? 'border-white scale-110' : 'border-white/25'
                                }`}
                                style={{ backgroundColor: sw.color }}
                              >
                                {selected && <Check className="w-3.5 h-3.5 text-black" />}
                              </span>
                              <span className="text-[9px] text-neutral-400">{sw.name}</span>
                            </button>
                          );
                        })}
                      </div>

                      <div className="flex gap-1.5 pt-1">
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

                      <button
                        type="button"
                        onClick={() => setMotionTestToggle((v) => !v)}
                        className="w-full flex items-center justify-between px-3 py-2 rounded-xl bg-[#1B1B22] text-[11px] text-neutral-300"
                      >
                        <span>Tap to test {prefs.animStyle} motion</span>
                        <span
                          className="w-5 h-5 rounded-full inline-block"
                          style={{
                            backgroundColor: accentHex,
                            transform: motionTestToggle
                              ? 'translateX(4px) scale(1.25)'
                              : 'translateX(-4px) scale(0.88)',
                            transition: `transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                          }}
                        />
                      </button>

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
                          <span className="text-neutral-200">Custom Hue &amp; Saturation</span>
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

                  {settingsRoute === 'others' && (
                    <>
                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-3">
                        <div className="flex items-center justify-between">
                          <div className="flex items-center gap-2">
                            <Lock className="w-4 h-4" style={{ color: accentHex }} />
                            <p className="text-xs font-semibold text-white">
                              Private Vault ({prefs.privatePackages.length} hidden)
                            </p>
                          </div>
                          {settingsVaultUnlocked && (
                            <button
                              type="button"
                              onClick={() => {
                                setSettingsVaultUnlocked(false);
                                setSettingsPassInput('');
                              }}
                              className="px-2.5 py-1 rounded-full bg-white/10 text-[10px] text-white"
                            >
                              Lock
                            </button>
                          )}
                        </div>
                        {!settingsVaultUnlocked ? (
                          <div className="space-y-2">
                            <div className="flex gap-1.5">
                              <input
                                type="password"
                                value={settingsPassInput}
                                onChange={(e) => setSettingsPassInput(e.target.value)}
                                placeholder="Password (1234)"
                                className="flex-1 px-3 py-2 rounded-xl bg-black border border-white/15 text-xs text-white focus:outline-none"
                              />
                              <button
                                type="button"
                                onClick={() => {
                                  if (settingsPassInput === '1234' || settingsPassInput.length >= 4) {
                                    setSettingsVaultUnlocked(true);
                                    setSettingsPassInput('');
                                  } else {
                                    setLaunchToast('Enter 1234 or tap Fingerprint / Decipher');
                                  }
                                }}
                                className="px-3.5 py-2 rounded-xl text-xs font-semibold"
                                style={{
                                  backgroundColor: accentHex,
                                  color: prefs.accentSaturation <= 1 ? '#000' : '#fff',
                                }}
                              >
                                Unlock
                              </button>
                            </div>
                            <div className="flex gap-2">
                              <button
                                type="button"
                                onClick={() => setSettingsVaultUnlocked(true)}
                                className="flex-1 py-2 rounded-full border border-white/15 text-[11px] text-white flex items-center justify-center gap-1.5 hover:bg-white/10"
                              >
                                <Fingerprint className="w-3.5 h-3.5" style={{ color: accentHex }} />
                                Fingerprint
                              </button>
                              <button
                                type="button"
                                onClick={() => {
                                  setLaunchToast('Decipher notification sent · verifying...');
                                  setTimeout(() => setSettingsVaultUnlocked(true), 600);
                                }}
                                className="flex-1 py-2 rounded-full bg-white/10 text-[11px] font-medium text-white flex items-center justify-center gap-1.5 hover:bg-white/15"
                              >
                                <Bell className="w-3.5 h-3.5" style={{ color: accentHex }} />
                                Decipher
                              </button>
                            </div>
                          </div>
                        ) : (
                          <div className="space-y-2">
                            {privateApps.length === 0 ? (
                              <p className="text-[11px] text-neutral-400">
                                No private apps. Right-click any drawer app to hide it here.
                              </p>
                            ) : (
                              privateApps.map((app) => (
                                <div
                                  key={app.packageName}
                                  className="flex items-center justify-between px-3 py-2 rounded-xl bg-white/[0.05]"
                                >
                                  <button
                                    type="button"
                                    onClick={() => launchApp(app)}
                                    className="flex items-center gap-2.5 text-left flex-1 min-w-0"
                                  >
                                    <AppIconTile
                                      packageName={app.packageName}
                                      monogram={app.monogram}
                                      accentHex={app.accentHex}
                                      shapeClass={shapeClass}
                                      sizeClass="w-7 h-7"
                                    />
                                    <span className="text-xs text-white truncate">{app.label}</span>
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => togglePrivatePackage(app.packageName)}
                                    className="p-1 text-neutral-400 hover:text-white"
                                    title="Unhide"
                                  >
                                    <X className="w-3.5 h-3.5" />
                                  </button>
                                </div>
                              ))
                            )}
                          </div>
                        )}
                      </div>

                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-3.5 space-y-2">
                        <p className="text-xs font-semibold text-white">Backup &amp; Restore</p>
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={() => {
                              navigator.clipboard?.writeText(JSON.stringify(prefs, null, 2));
                              setLaunchToast('Copied settings JSON');
                            }}
                            className="flex-1 py-2 rounded-full border border-white/15 text-[11px] text-white hover:bg-white/10"
                          >
                            Copy JSON
                          </button>
                          <button
                            type="button"
                            onClick={() => setBackupRestoreOpen((v) => !v)}
                            className="flex-1 py-2 rounded-full border border-white/15 text-[11px] text-white hover:bg-white/10"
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
                              className="w-full py-1.5 rounded-full text-[11px] font-semibold text-black"
                              style={{ backgroundColor: accentHex }}
                            >
                              Apply Backup
                            </button>
                          </div>
                        )}
                      </div>

                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-3.5 space-y-2.5">
                        <div className="flex items-center justify-between">
                          <p className="text-xs font-semibold text-white">In-App Updater</p>
                          <button
                            type="button"
                            onClick={() => setScreen('settings_welcome')}
                            className="text-[10px] text-neutral-400 hover:text-white underline"
                          >
                            Replay First Launch
                          </button>
                        </div>
                        <p className="text-[11px] font-mono text-neutral-400">
                          Build #43 · latest · updates in-app
                        </p>
                        {updateStatus === 'checking' && (
                          <p className="text-[11px] text-neutral-300">Checking GitHub releases &amp; OTA...</p>
                        )}
                        {updateStatus === 'uptodate' && (
                          <p className="text-[11px]" style={{ color: accentHex }}>
                            Up to date · OTA bundle synced
                          </p>
                        )}
                        {updateStatus === 'available' && (
                          <p className="text-[11px]" style={{ color: accentHex }}>
                            Update #44 ready · installs inside Fluix
                          </p>
                        )}
                        {updateStatus === 'downloading' && (
                          <div className="space-y-1.5">
                            <p className="text-[11px]" style={{ color: accentHex }}>
                              Downloading update in Fluix ({downloadProgress}%)...
                            </p>
                            <div className="w-full h-1.5 rounded-full bg-white/10 overflow-hidden">
                              <div
                                className="h-full rounded-full transition-all duration-150"
                                style={{ width: `${downloadProgress}%`, backgroundColor: accentHex }}
                              />
                            </div>
                          </div>
                        )}
                        {updateStatus === 'ready' && (
                          <p className="text-[11px]" style={{ color: accentHex }}>
                            Update ready! Tap Install to apply inside Fluix.
                          </p>
                        )}
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={() => {
                              setUpdateStatus('checking');
                              setTimeout(() => setUpdateStatus('available'), 600);
                            }}
                            className="flex-1 py-2 rounded-full border border-white/15 text-[11px] text-white hover:bg-white/10"
                          >
                            Check updates
                          </button>
                          <button
                            type="button"
                            onClick={() => setScreen('web_activity')}
                            className="flex-1 py-2 rounded-full border border-white/15 text-[11px] text-white hover:bg-white/10"
                          >
                            What's New
                          </button>
                        </div>
                        {updateStatus === 'available' && (
                          <button
                            type="button"
                            onClick={() => {
                              setUpdateStatus('downloading');
                              setDownloadProgress(15);
                              let p = 15;
                              const timer = setInterval(() => {
                                p += 25;
                                if (p >= 100) {
                                  clearInterval(timer);
                                  setDownloadProgress(100);
                                  setUpdateStatus('ready');
                                  setLaunchToast('Downloaded inside Fluix · ready to install');
                                } else {
                                  setDownloadProgress(p);
                                }
                              }, 220);
                            }}
                            className="w-full py-2 rounded-full text-[11px] font-semibold text-black flex items-center justify-center gap-1.5"
                            style={{ backgroundColor: accentHex }}
                          >
                            <Download className="w-3.5 h-3.5" />
                            Update inside Fluix
                          </button>
                        )}
                        {updateStatus === 'ready' && (
                          <button
                            type="button"
                            onClick={() => {
                              setUpdateStatus('uptodate');
                              setLaunchToast('Launched Android in-app installer');
                            }}
                            className="w-full py-2 rounded-full text-[11px] font-semibold text-black flex items-center justify-center gap-1.5"
                            style={{ backgroundColor: accentHex }}
                          >
                            Install update now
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
                        Build #43 · latest · {updateStatus === 'available' || updateStatus === 'ready' ? 'ota' : 'bundled'}
                      </p>
                    </div>
                  </div>
                  <div className="rounded-xl bg-[#121216] border border-[#24242b] p-4 space-y-2">
                    <h5 className="text-xs font-semibold text-white">Fluix Launcher &amp; Self-Updater (v1.3)</h5>
                    <ul className="text-[11px] text-neutral-400 space-y-1.5 list-disc pl-4">
                      <li>Icon Changer Support: preserves custom images and launches target apps directly.</li>
                      <li>Clean Home without top search bar &amp; removed forced A–Z drawer sorting.</li>
                      <li>Swipe down at the top of the App Drawer to close smoothly.</li>
                      <li>Expressive spring animations across Home, drawer, folders, and Settings, plus in-app self-updater.</li>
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
                Test the 5×6 top-left Home grid, 5-col drawer, and dynamic Glyph / icon-changer PinActivity confirmation sheet.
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
              Active Time Bucket (drives top 5 Smart Suggestions)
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
                Test PinActivity Confirmation Sheet
              </p>
              <p className="text-xs text-neutral-500">
                Pops up the dynamic confirmation modal and places accepted items in the top-leftmost spot.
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
                Changes made inside the Fluix Main Menu, Home Grid, or Drawer update this JSON structure in real time.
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
              <span className="text-neutral-500 block">Pinning</span>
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
              <span className="text-neutral-500 block">Home Grid</span>
              <span className="font-medium text-neutral-900 tabular-nums mt-0.5 block">
                {prefs.homeItems.length} / {HOME_COLS * HOME_ROWS}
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
                homeItems: prefs.homeItems.map((i) => ({
                  id: i.id,
                  type: i.type,
                  label: i.label,
                  row: i.row,
                  col: i.col,
                })),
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
