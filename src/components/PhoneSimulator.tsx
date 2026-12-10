import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bell,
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
  Image as ImageIcon,
  LayoutGrid,
  Lock,
  Mail,
  MapPin,
  MessageSquare,
  MoreHorizontal,
  Music,
  Phone,
  PlusSquare,
  RefreshCw,
  Search,
  Settings,
  Shield,
  Sliders,
  Terminal as TerminalIcon,
  Trash2,
  Users,
  Wallet,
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
type SettingsRoute = 'menu' | 'home_pins' | 'look' | 'others' | 'script' | 'print' | 'stealth';

const ICON_PACK_OPTIONS = [
  { id: '', name: 'System Default', desc: 'Original adaptive icons' },
  { id: 'com.ginlemon.iconpackstudio.mono', name: 'Icon Pack Studio · Mono', desc: 'appfilter + scale 0.78 + mask' },
  { id: 'com.fluix.pack.carbon', name: 'Carbon Mask', desc: 'iconback + iconupon + crisp frame' },
  { id: 'com.nova.mint', name: 'Nova Mint', desc: 'Tinted iconback + rim glow' },
] as const;

const HOME_COLS = 4;
const HOME_ROWS = 6;

function getIconRadiusPx(shape: IconShape, sizePx: number): number {
  if (shape === 'circle') return Math.round(sizePx * 0.5 * 10) / 10;
  if (shape === 'squircle') return Math.round(sizePx * 0.24 * 10) / 10;
  return Math.round(sizePx * 0.09 * 10) / 10;
}

function getCardRadiusPx(shape: IconShape, minSidePx: number): number {
  if (shape === 'circle') return Math.round(minSidePx * 0.24 * 10) / 10;
  if (shape === 'squircle') return Math.round(minSidePx * 0.16 * 10) / 10;
  return Math.round(minSidePx * 0.06 * 10) / 10;
}

const ACCENT_SWATCHES = [
  { name: 'Mono', hue: 210, sat: 0, color: '#FFFFFF' },
  { name: 'Cobalt', hue: 218, sat: 85, color: '#3B82F6' },
  { name: 'Emerald', hue: 156, sat: 78, color: '#10B981' },
  { name: 'Violet', hue: 262, sat: 80, color: '#8B5CF6' },
  { name: 'Amber', hue: 38, sat: 90, color: '#F59E0B' },
  { name: 'Rose', hue: 346, sat: 82, color: '#F43F5E' },
];

function rectsOverlap(
  r1: number,
  c1: number,
  rs1: number,
  cs1: number,
  r2: number,
  c2: number,
  rs2: number,
  cs2: number
): boolean {
  return r1 < r2 + rs2 && r1 + rs1 > r2 && c1 < c2 + cs2 && c1 + cs1 > c2;
}

function canFitOnPage(
  items: HomeGridItem[],
  cols: number,
  rows: number,
  page: number,
  row: number,
  col: number,
  colSpan: number,
  rowSpan: number,
  ignoreItemId?: string
): boolean {
  if (row < 0 || col < 0 || row + rowSpan > rows || col + colSpan > cols) return false;
  return !items.some(
    (other) =>
      !other.isDock &&
      other.page === page &&
      other.id !== ignoreItemId &&
      rectsOverlap(row, col, rowSpan, colSpan, other.row, other.col, other.rowSpan || 1, other.colSpan || 1)
  );
}

function findTopLeftSlot(
  items: HomeGridItem[],
  cols: number = HOME_COLS,
  rows: number = HOME_ROWS,
  page: number = 0,
  colSpan: number = 1,
  rowSpan: number = 1
): { page: number; row: number; col: number } {
  const safeCS = Math.max(1, Math.min(cols, colSpan));
  const safeRS = Math.max(1, Math.min(rows, rowSpan));
  for (let r = 0; r <= rows - safeRS; r++) {
    for (let c = 0; c <= cols - safeCS; c++) {
      if (canFitOnPage(items, cols, rows, page, r, c, safeCS, safeRS)) {
        return { page, row: r, col: c };
      }
    }
  }
  return { page: page + 1, row: 0, col: 0 };
}

function renderAppGlyph(packageName: string, monogram: string, iconPx: number = 16) {
  const style = { width: iconPx, height: iconPx };
  switch (packageName) {
    case 'com.android.calculator2':
      return <Calculator className="text-white" style={style} />;
    case 'com.android.camera2':
      return <Camera className="text-white" style={style} />;
    case 'com.google.android.deskclock':
      return <Clock className="text-white" style={style} />;
    case 'com.android.contacts':
      return <Users className="text-white" style={style} />;
    case 'com.android.documentsui':
      return <Folder className="text-white" style={style} />;
    case 'com.google.android.apps.photos':
      return <ImageIcon className="text-white" style={style} />;
    case 'com.github.android':
      return <GitBranch className="text-white" style={style} />;
    case 'com.google.android.gm':
      return <Mail className="text-white" style={style} />;
    case 'com.google.android.apps.maps':
      return <MapPin className="text-white" style={style} />;
    case 'com.google.android.apps.messaging':
      return <MessageSquare className="text-white" style={style} />;
    case 'org.mozilla.firefox':
      return <Compass className="text-white" style={style} />;
    case 'md.obsidian':
      return <FileText className="text-white" style={style} />;
    case 'com.android.dialer':
      return <Phone className="text-white" style={style} />;
    case 'com.android.settings':
      return <Settings className="text-white" style={style} />;
    case 'org.thoughtcrime.securesms':
      return <Shield className="text-white" style={style} />;
    case 'com.spotify.music':
      return <Music className="text-white" style={style} />;
    case 'com.termux':
      return <TerminalIcon className="text-white" style={style} />;
    case 'com.authenticator.vault':
      return <Lock className="text-white" style={style} />;
    case 'com.bank.mobile':
      return <Wallet className="text-white" style={style} />;
    default:
      return (
        <span
          className="font-semibold text-white leading-none"
          style={{ fontSize: Math.max(10, Math.round(iconPx * 0.72)) }}
        >
          {monogram}
        </span>
      );
  }
}

const AppIconTile: React.FC<{
  packageName: string;
  monogram: string;
  accentHex: string;
  shapeClass: string;
  sizeClass?: string;
  sizePx?: number;
  borderRadiusPx?: number;
  customIconUrl?: string;
  iconPack?: string;
}> = ({
  packageName,
  monogram,
  accentHex,
  shapeClass,
  sizeClass = 'w-10 h-10',
  sizePx,
  borderRadiusPx,
  customIconUrl,
  iconPack,
}) => {
  const glyphPx = sizePx ? Math.max(13, Math.round(sizePx * 0.42)) : 16;
  const boxStyle: React.CSSProperties = {
    ...(sizePx ? { width: sizePx, height: sizePx } : {}),
    ...(borderRadiusPx !== undefined ? { borderRadius: borderRadiusPx } : {}),
  };
  if (customIconUrl) {
    return (
      <div
        className={`${sizePx ? '' : sizeClass} ${borderRadiusPx === undefined ? shapeClass : ''} overflow-hidden flex items-center justify-center shrink-0`}
        style={boxStyle}
      >
        <img
          src={customIconUrl}
          alt=""
          draggable={false}
          className="w-full h-full object-contain"
        />
      </div>
    );
  }
  const activePack = iconPack || '';
  if (activePack) {
    const isMonoPack = activePack === 'com.ginlemon.iconpackstudio.mono';
    const isCarbonPack = activePack === 'com.fluix.pack.carbon';
    const backBg = isMonoPack
      ? 'linear-gradient(145deg, #27272A, #0D0D10)'
      : isCarbonPack
      ? 'linear-gradient(145deg, #18181D, #070709)'
      : 'linear-gradient(145deg, #0D2F27, #061813)';
    const rimBorder = isMonoPack
      ? '1.25px solid rgba(255,255,255,0.28)'
      : isCarbonPack
      ? '1.5px solid rgba(255,255,255,0.42)'
      : '1.25px solid rgba(52,211,153,0.55)';
    return (
      <div
        className={`relative overflow-hidden ${sizePx ? '' : sizeClass} ${borderRadiusPx === undefined ? shapeClass : ''} flex items-center justify-center shadow-sm shrink-0`}
        style={{ background: backBg, border: rimBorder, ...boxStyle }}
      >
        <div
          className="flex items-center justify-center rounded-[24%]"
          style={{
            width: '74%',
            height: '74%',
            backgroundColor: isMonoPack ? '#1F1F24' : isCarbonPack ? '#111116' : accentHex,
            filter: isMonoPack ? 'grayscale(1) contrast(1.15)' : undefined,
          }}
        >
          {packageName === 'com.fluix.launcher' ? (
            <FourPointStar style={{ width: Math.round(glyphPx * 0.8), height: Math.round(glyphPx * 0.8) }} color="#FFFFFF" />
          ) : (
            renderAppGlyph(packageName, monogram, Math.max(11, Math.round(glyphPx * 0.82)))
          )}
        </div>
        <div
          className="pointer-events-none absolute inset-0"
          style={{
            background: 'linear-gradient(180deg, rgba(255,255,255,0.16) 0%, transparent 45%)',
          }}
        />
      </div>
    );
  }
  if (packageName === 'com.fluix.launcher') {
    return (
      <div
        className={`${sizePx ? '' : sizeClass} ${borderRadiusPx === undefined ? shapeClass : ''} bg-white flex items-center justify-center shadow-sm shrink-0`}
        style={boxStyle}
      >
        <FourPointStar style={{ width: glyphPx, height: glyphPx }} color="#000" />
      </div>
    );
  }
  return (
    <div
      className={`${sizePx ? '' : sizeClass} ${borderRadiusPx === undefined ? shapeClass : ''} flex items-center justify-center shadow-sm shrink-0`}
      style={{ backgroundColor: accentHex, ...boxStyle }}
    >
      {renderAppGlyph(packageName, monogram, glyphPx)}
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
  const [stealthNotifOpen, setStealthNotifOpen] = useState(false);
  const [stealthNotifScript, setStealthNotifScript] = useState('');
  const [stealthError, setStealthError] = useState('');
  const [stealthAddOpen, setStealthAddOpen] = useState(false);
  const [scriptSetupInput, setScriptSetupInput] = useState('');
  const [launchToast, setLaunchToast] = useState<string | null>(null);
  const [pendingPinRequest, setPendingPinRequest] = useState<PinnedShortcut | null>(null);
  const [pinReqCols, setPinReqCols] = useState(1);
  const [pinReqRows, setPinReqRows] = useState(1);
  const [backupRestoreOpen, setBackupRestoreOpen] = useState(false);
  const [restoreText, setRestoreText] = useState('');
  const [updateStatus, setUpdateStatus] = useState<
    'idle' | 'checking' | 'uptodate' | 'available' | 'downloading' | 'ready'
  >('idle');
  const [downloadProgress, setDownloadProgress] = useState(0);
  const [motionTestToggle, setMotionTestToggle] = useState(false);
  const [contextApp, setContextApp] = useState<AndroidAppItem | null>(null);
  const [contextHomeItem, setContextHomeItem] = useState<HomeGridItem | null>(null);
  const [currentPage, setCurrentPage] = useState(0);
  const [emptyMenuOpen, setEmptyMenuOpen] = useState(false);

  type HoverDragTarget =
    | { kind: 'grid'; page: number; row: number; col: number }
    | { kind: 'dock'; insertIndex: number };

  interface HoverDragSession {
    item: HomeGridItem;
    sourceApp?: AndroidAppItem;
    isNewFromDrawer: boolean;
    startX: number;
    startY: number;
    clientX: number;
    clientY: number;
    active: boolean;
    movedBeyondTap: boolean;
    target: HoverDragTarget | null;
  }

  const [hoverDrag, setHoverDrag] = useState<HoverDragSession | null>(null);
  const hoverSessionRef = useRef<HoverDragSession | null>(null);
  const pointerActiveOnItemRef = useRef(false);
  const holdTimerRef = useRef<number | null>(null);
  const edgeFlipTimerRef = useRef<number | null>(null);
  const pendingEdgeDirRef = useRef<number>(0);
  const suppressNextClickRef = useRef(false);

  const phoneScreenRef = useRef<HTMLDivElement | null>(null);
  const homeGridRef = useRef<HTMLDivElement | null>(null);
  const dockRef = useRef<HTMLDivElement | null>(null);
  const iconFileInputRef = useRef<HTMLInputElement | null>(null);
  const dragStartY = useRef<number | null>(null);
  const drawerListRef = useRef<HTMLDivElement | null>(null);

  const clampedAppSize = Math.max(85, Math.min(200, prefs.appSizePercent ?? 100));
  const homeCellPx = Math.floor(Math.min(288 / Math.max(1, prefs.homeCols), 408 / Math.max(1, prefs.homeRows)));
  const homeIconPx = Math.round(44 * (clampedAppSize / 100));
  const dockIconPx = Math.min(44, homeIconPx);
  const homeIconRadiusPx = getIconRadiusPx(prefs.iconShape, homeIconPx);
  const dockIconRadiusPx = getIconRadiusPx(prefs.iconShape, dockIconPx);

  const accentHex = useMemo(
    () => hslToHex(prefs.accentHue, prefs.accentSaturation, 60),
    [prefs.accentHue, prefs.accentSaturation]
  );
  const accentBtnText = prefs.accentSaturation <= 1 ? '#000000' : '#FFFFFF';

  const motionSpec = useMemo(() => {
    if (prefs.lightweightMode) {
      return {
        durationMs: 80,
        easing: 'linear',
        drawerScale: 0.99,
        drawerShiftY: 16,
        homeShrink: 0.98,
      };
    }
    if (prefs.animStyle === 'sharp') {
      return {
        durationMs: Math.max(48, Math.min(110, Math.round(75 / Math.max(0.5, prefs.animIntensity)))),
        easing: 'cubic-bezier(0.15, 0.95, 0.25, 1)',
        drawerScale: 0.985,
        drawerShiftY: 18,
        homeShrink: 0.975,
      };
    }
    if (prefs.animStyle === 'soft') {
      return {
        durationMs: Math.round(540 * prefs.animIntensity),
        easing: 'cubic-bezier(0.12, 0.96, 0.24, 1)',
        drawerScale: 0.91,
        drawerShiftY: 64,
        homeShrink: 0.9,
      };
    }
    if (prefs.animStyle === 'bounce') {
      return {
        durationMs: Math.round(450 * prefs.animIntensity),
        easing: 'cubic-bezier(0.34, 1.65, 0.64, 1)',
        drawerScale: 0.87,
        drawerShiftY: 74,
        homeShrink: 0.88,
      };
    }
    return {
      durationMs: Math.round(290 * prefs.animIntensity),
      easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
      drawerScale: 0.94,
      drawerShiftY: 44,
      homeShrink: 0.93,
    };
  }, [prefs.animIntensity, prefs.animStyle, prefs.lightweightMode]);

  useEffect(() => {
    if (!drawerOpen) {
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

  const simulateExternalPinRequest = (app: AndroidAppItem, initialCols: number = 1, initialRows: number = 1) => {
    if (!prefs.isDefaultLauncher) {
      setLaunchToast('Set Fluix as default Home first');
      return;
    }
    if (!prefs.shortcutPinningEnabled) {
      setLaunchToast('Enable Shortcut Pinning in Fluix Main Menu');
      return;
    }
    setPinReqCols(Math.max(1, Math.min(prefs.homeCols, initialCols)));
    setPinReqRows(Math.max(1, Math.min(prefs.homeRows, initialRows)));
    setPendingPinRequest({
      id: `${app.packageName}\u0001custom_${Date.now()}`,
      packageName: app.packageName,
      shortcutId: app.label,
      label: app.label,
      iconKey: app.monogram,
      customTint: app.accentHex,
    });
  };

  const acceptPinRequest = () => {
    if (!pendingPinRequest) return;
    setPrefs((prev) => {
      const safeCS = Math.max(1, Math.min(prev.homeCols, pinReqCols));
      const safeRS = Math.max(1, Math.min(prev.homeRows, pinReqRows));
      const slot = findTopLeftSlot(prev.homeItems, prev.homeCols, prev.homeRows, currentPage, safeCS, safeRS);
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
        colSpan: safeCS,
        rowSpan: safeRS,
        isDock: false,
      };
      return {
        ...prev,
        homeItems: [...prev.homeItems, gridItem],
        pinnedShortcuts: [...prev.pinnedShortcuts, pendingPinRequest],
      };
    });
    setPendingPinRequest(null);
    setLaunchToast(`Pinned ${pinReqCols}×${pinReqRows} to empty spot`);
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

  const latestDragCtx = useRef({ prefs, currentPage });
  latestDragCtx.current = { prefs, currentPage };

  const computeHoverTarget = (
    clientX: number,
    clientY: number,
    sessionItem: HomeGridItem,
    activePage: number,
    currentPrefs: FluixPrefs
  ): HoverDragTarget | null => {
    const cs = sessionItem.colSpan || 1;
    const rs = sessionItem.rowSpan || 1;

    if (cs === 1 && rs === 1 && currentPrefs.dockEnabled && dockRef.current) {
      const dockRect = dockRef.current.getBoundingClientRect();
      if (
        clientY >= dockRect.top - 10 &&
        clientY <= dockRect.bottom + 14 &&
        clientX >= dockRect.left - 8 &&
        clientX <= dockRect.right + 8
      ) {
        const otherDock = currentPrefs.homeItems
          .filter((i) => i.isDock && i.id !== sessionItem.id)
          .sort((a, b) => a.col - b.col);
        if (otherDock.length < currentPrefs.homeCols) {
          const slotW = dockRect.width / currentPrefs.homeCols;
          const totalSlots = otherDock.length + 1;
          const stripStartX = dockRect.left + (dockRect.width - totalSlots * slotW) / 2;
          const relX = clientX - stripStartX;
          const insertIndex = Math.max(0, Math.min(otherDock.length, Math.floor(relX / slotW)));
          return { kind: 'dock', insertIndex };
        }
      }
    }

    if (homeGridRef.current) {
      const gridRect = homeGridRef.current.getBoundingClientRect();
      if (
        clientY >= gridRect.top - 14 &&
        clientY <= gridRect.bottom + 14 &&
        clientX >= gridRect.left - 12 &&
        clientX <= gridRect.right + 12
      ) {
        const cellW = gridRect.width / currentPrefs.homeCols;
        const cellH = gridRect.height / currentPrefs.homeRows;
        const rawCol = Math.round((clientX - gridRect.left) / cellW - cs / 2);
        const rawRow = Math.round((clientY - gridRect.top) / cellH - rs / 2);
        const col = Math.max(0, Math.min(currentPrefs.homeCols - cs, rawCol));
        const row = Math.max(0, Math.min(currentPrefs.homeRows - rs, rawRow));
        if (
          canFitOnPage(
            currentPrefs.homeItems,
            currentPrefs.homeCols,
            currentPrefs.homeRows,
            activePage,
            row,
            col,
            cs,
            rs,
            sessionItem.id
          )
        ) {
          return { kind: 'grid', page: activePage, row, col };
        }
      }
    }

    return null;
  };

  useEffect(() => {
    const clearTimers = () => {
      if (holdTimerRef.current !== null) {
        window.clearTimeout(holdTimerRef.current);
        holdTimerRef.current = null;
      }
      if (edgeFlipTimerRef.current !== null) {
        window.clearTimeout(edgeFlipTimerRef.current);
        edgeFlipTimerRef.current = null;
      }
      pendingEdgeDirRef.current = 0;
    };

    const handlePointerMove = (e: PointerEvent) => {
      const s = hoverSessionRef.current;
      if (!s) return;

      const dist = Math.hypot(e.clientX - s.startX, e.clientY - s.startY);
      const { prefs: curPrefs, currentPage: curPage } = latestDragCtx.current;

      if (!s.active && dist > 8) {
        if (holdTimerRef.current !== null) {
          window.clearTimeout(holdTimerRef.current);
          holdTimerRef.current = null;
        }
        s.active = true;
        s.movedBeyondTap = true;
        if (s.isNewFromDrawer) {
          setDrawerOpen(false);
          setDrawerSearchOpen(false);
          setQuery('');
        }
      }

      if (s.active) {
        if (dist > 10) s.movedBeyondTap = true;
        s.clientX = e.clientX;
        s.clientY = e.clientY;
        s.target = computeHoverTarget(e.clientX, e.clientY, s.item, curPage, curPrefs);

        if (phoneScreenRef.current && curPrefs.homePageCount > 1) {
          const rect = phoneScreenRef.current.getBoundingClientRect();
          const dir =
            e.clientX < rect.left + 26 && curPage > 0
              ? -1
              : e.clientX > rect.right - 26 && curPage < curPrefs.homePageCount - 1
              ? 1
              : 0;
          if (dir !== pendingEdgeDirRef.current) {
            if (edgeFlipTimerRef.current !== null) {
              window.clearTimeout(edgeFlipTimerRef.current);
              edgeFlipTimerRef.current = null;
            }
            pendingEdgeDirRef.current = dir;
            if (dir !== 0) {
              edgeFlipTimerRef.current = window.setTimeout(() => {
                setCurrentPage((p) => {
                  const next = Math.max(0, Math.min(latestDragCtx.current.prefs.homePageCount - 1, p + dir));
                  const sess = hoverSessionRef.current;
                  if (sess && sess.active) {
                    sess.target = computeHoverTarget(
                      sess.clientX,
                      sess.clientY,
                      sess.item,
                      next,
                      latestDragCtx.current.prefs
                    );
                    setHoverDrag({ ...sess });
                  }
                  return next;
                });
                pendingEdgeDirRef.current = 0;
                edgeFlipTimerRef.current = null;
              }, 380);
            }
          }
        }

        setHoverDrag({ ...s });
      }
    };

    const handlePointerUp = () => {
      const s = hoverSessionRef.current;
      pointerActiveOnItemRef.current = false;
      clearTimers();
      if (!s) return;
      hoverSessionRef.current = null;

      if (!s.active) {
        setHoverDrag(null);
        return;
      }

      suppressNextClickRef.current = true;
      window.setTimeout(() => {
        suppressNextClickRef.current = false;
      }, 80);

      if (!s.movedBeyondTap) {
        setHoverDrag(null);
        if (s.isNewFromDrawer && s.sourceApp) {
          setContextApp(s.sourceApp);
        } else if (!s.isNewFromDrawer) {
          setContextHomeItem(s.item);
        }
        return;
      }

      const finalTarget = s.target;
      setHoverDrag(null);

      if (!finalTarget) {
        setLaunchToast('Place on an empty space');
        return;
      }

      if (finalTarget.kind === 'dock') {
        setPrefs((prev) => {
          const otherDock = prev.homeItems
            .filter((i) => i.isDock && i.id !== s.item.id)
            .sort((a, b) => a.col - b.col);
          if (otherDock.length >= prev.homeCols) return prev;
          const insertIdx = Math.max(0, Math.min(otherDock.length, finalTarget.insertIndex));
          const updatedItem: HomeGridItem = {
            ...s.item,
            page: 0,
            row: 0,
            col: insertIdx,
            colSpan: 1,
            rowSpan: 1,
            isDock: true,
          };
          otherDock.splice(insertIdx, 0, updatedItem);
          const reindexedDock = otherDock.map((it, idx) => ({ ...it, col: idx, isDock: true }));
          const nonDock = prev.homeItems.filter((i) => !i.isDock && i.id !== s.item.id);
          return { ...prev, homeItems: [...nonDock, ...reindexedDock] };
        });
        setLaunchToast(`Placed ${s.item.label} in symmetrical dock`);
      } else {
        setPrefs((prev) => {
          const cs = s.item.colSpan || 1;
          const rs = s.item.rowSpan || 1;
          if (
            !canFitOnPage(
              prev.homeItems,
              prev.homeCols,
              prev.homeRows,
              finalTarget.page,
              finalTarget.row,
              finalTarget.col,
              cs,
              rs,
              s.item.id
            )
          ) {
            return prev;
          }
          const placed: HomeGridItem = {
            ...s.item,
            page: finalTarget.page,
            row: finalTarget.row,
            col: finalTarget.col,
            isDock: false,
          };
          const remaining = prev.homeItems.filter((i) => i.id !== s.item.id);
          const nonDock = remaining.filter((i) => !i.isDock);
          const dock = remaining
            .filter((i) => i.isDock)
            .sort((a, b) => a.col - b.col)
            .map((it, idx) => ({ ...it, col: idx }));
          return { ...prev, homeItems: [...nonDock, ...dock, placed] };
        });
        setLaunchToast(`Placed ${s.item.label} at Row ${finalTarget.row + 1}, Col ${finalTarget.col + 1}`);
      }
    };

    window.addEventListener('pointermove', handlePointerMove);
    window.addEventListener('pointerup', handlePointerUp);
    window.addEventListener('pointercancel', handlePointerUp);
    return () => {
      clearTimers();
      window.removeEventListener('pointermove', handlePointerMove);
      window.removeEventListener('pointerup', handlePointerUp);
      window.removeEventListener('pointercancel', handlePointerUp);
    };
  }, [setPrefs]);

  const startHomeOrDockHoverPress = (e: React.PointerEvent, item: HomeGridItem) => {
    if (e.button !== 0 || contextHomeItem || contextApp || emptyMenuOpen || pendingPinRequest) return;
    e.stopPropagation();
    pointerActiveOnItemRef.current = true;
    dragStartY.current = null;
    if (holdTimerRef.current !== null) window.clearTimeout(holdTimerRef.current);

    const session: HoverDragSession = {
      item,
      isNewFromDrawer: false,
      startX: e.clientX,
      startY: e.clientY,
      clientX: e.clientX,
      clientY: e.clientY,
      active: false,
      movedBeyondTap: false,
      target: null,
    };
    hoverSessionRef.current = session;

    holdTimerRef.current = window.setTimeout(() => {
      const s = hoverSessionRef.current;
      if (!s) return;
      s.active = true;
      s.target = computeHoverTarget(
        s.clientX,
        s.clientY,
        s.item,
        latestDragCtx.current.currentPage,
        latestDragCtx.current.prefs
      );
      setHoverDrag({ ...s });
      holdTimerRef.current = null;
    }, 280);
  };

  const startDrawerAppHoverPress = (e: React.PointerEvent, app: AndroidAppItem) => {
    if (e.button !== 0 || contextApp || pendingPinRequest) return;
    dragStartY.current = e.clientY;
    if (holdTimerRef.current !== null) window.clearTimeout(holdTimerRef.current);

    const tempItem: HomeGridItem = {
      id: `app:${app.packageName}:${Date.now()}`,
      type: 'app',
      packageName: app.packageName,
      label: app.label,
      iconKey: app.monogram,
      customTint: app.accentHex,
      page: currentPage,
      row: 0,
      col: 0,
      colSpan: 1,
      rowSpan: 1,
      isDock: false,
    };
    const session: HoverDragSession = {
      item: tempItem,
      sourceApp: app,
      isNewFromDrawer: true,
      startX: e.clientX,
      startY: e.clientY,
      clientX: e.clientX,
      clientY: e.clientY,
      active: false,
      movedBeyondTap: false,
      target: null,
    };
    hoverSessionRef.current = session;

    holdTimerRef.current = window.setTimeout(() => {
      const s = hoverSessionRef.current;
      if (!s) return;
      s.active = true;
      setDrawerOpen(false);
      setDrawerSearchOpen(false);
      setQuery('');
      s.target = computeHoverTarget(
        s.clientX,
        s.clientY,
        s.item,
        latestDragCtx.current.currentPage,
        latestDragCtx.current.prefs
      );
      setHoverDrag({ ...s });
      holdTimerRef.current = null;
    }, 280);
  };

  const handleCanvasPointerDown = (e: React.PointerEvent) => {
    if (
      pointerActiveOnItemRef.current ||
      hoverSessionRef.current?.active ||
      contextHomeItem ||
      emptyMenuOpen ||
      pendingPinRequest
    ) {
      dragStartY.current = null;
      return;
    }
    dragStartY.current = e.clientY;
  };

  const handleCanvasPointerUp = (e: React.PointerEvent) => {
    if (
      dragStartY.current === null ||
      pointerActiveOnItemRef.current ||
      hoverSessionRef.current?.active ||
      suppressNextClickRef.current ||
      contextHomeItem ||
      emptyMenuOpen ||
      pendingPinRequest
    ) {
      dragStartY.current = null;
      return;
    }
    const dy = e.clientY - dragStartY.current;
    dragStartY.current = null;

    if (dy < -48 && !drawerOpen) {
      setDrawerSearchOpen(false);
      setDrawerOpen(true);
      return;
    }
    if (dy > 48 && drawerOpen) {
      const scrollTop = drawerListRef.current?.scrollTop ?? 0;
      if (scrollTop <= 2) {
        setDrawerOpen(false);
        setDrawerSearchOpen(false);
        setQuery('');
      }
    }
  };

  const wp = WALLPAPERS[wallpaper];

  return (
    <div className="flex flex-col lg:flex-row gap-6 items-start">
      {/* Left/Center: Interactive Android Phone Canvas */}
      <div className="w-full lg:w-auto flex flex-col items-center shrink-0">
        <div className="relative w-[340px] h-[690px] rounded-[42px] bg-neutral-950 p-[10px] border border-neutral-800 shadow-2xl select-none">
          <div className="absolute top-[18px] left-1/2 -translate-x-1/2 w-3.5 h-3.5 rounded-full bg-black border border-neutral-800 z-40" />

          <div
            ref={phoneScreenRef}
            className="relative w-full h-full rounded-[32px] overflow-hidden bg-black text-white flex flex-col"
          >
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
                    onClick={() => {
                      setQuickSettingsOpen(false);
                      setStealthNotifOpen(true);
                      setStealthNotifScript('');
                      setStealthError('');
                    }}
                    className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                  >
                    <span className="flex items-center gap-2.5">
                      <Bell className="w-3.5 h-3.5" style={{ color: accentHex }} />
                      Stealth
                    </span>
                    <ChevronRight className="w-3.5 h-3.5 text-neutral-500" />
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setQuickSettingsOpen(false);
                      setWallpaper(wallpaper === 'alpine' ? 'concrete' : wallpaper === 'concrete' ? 'oled' : 'alpine');
                      setLaunchToast('Switched wallpaper');
                    }}
                    className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs hover:bg-white/10 transition-colors"
                  >
                    <span className="flex items-center gap-2.5">
                      <ImageIcon className="w-3.5 h-3.5 text-neutral-300" />
                      Wallpaper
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
                  className="relative z-10 flex-1 flex flex-col justify-between px-4 pt-1 pb-3"
                  style={{
                    opacity: drawerOpen ? 0 : 1,
                    transform: drawerOpen ? `scale(${motionSpec.homeShrink})` : 'scale(1)',
                    pointerEvents: drawerOpen ? 'none' : 'auto',
                    transition: `opacity ${motionSpec.durationMs}ms ${motionSpec.easing}, transform ${motionSpec.durationMs}ms ${motionSpec.easing}`,
                  }}
                >
                  <div className="flex-1 flex flex-col items-center justify-center">
                      <div
                        ref={homeGridRef}
                        className="relative grid gap-0 mx-auto"
                        style={{
                          width: homeCellPx * prefs.homeCols,
                          height: homeCellPx * prefs.homeRows,
                          gridTemplateColumns: `repeat(${prefs.homeCols}, ${homeCellPx}px)`,
                          gridTemplateRows: `repeat(${prefs.homeRows}, ${homeCellPx}px)`,
                        }}
                      >
                        {Array.from({ length: prefs.homeRows * prefs.homeCols }).map((_, idx) => {
                          const r = Math.floor(idx / prefs.homeCols);
                          const c = idx % prefs.homeCols;
                          const covering = prefs.homeItems.find(
                            (i) =>
                              !i.isDock &&
                              i.page === currentPage &&
                              i.id !== (hoverDrag?.active ? hoverDrag.item.id : undefined) &&
                              r >= i.row &&
                              r < i.row + (i.rowSpan || 1) &&
                              c >= i.col &&
                              c < i.col + (i.colSpan || 1)
                          );
                          if (covering) return null;
                          return (
                            <div
                              key={`empty-${r}-${c}`}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                setEmptyMenuOpen(true);
                              }}
                              title="Right-click for Home options"
                              className="transition-all"
                              style={{
                                width: homeCellPx,
                                height: homeCellPx,
                                gridColumnStart: c + 1,
                                gridRowStart: r + 1,
                                borderRadius: getCardRadiusPx(prefs.iconShape, homeCellPx),
                                border: hoverDrag?.active ? '1px dashed rgba(255,255,255,0.16)' : '1px solid transparent',
                              }}
                            />
                          );
                        })}

                        {/* Empty-space hover target indicator */}
                        {hoverDrag?.active &&
                          hoverDrag.target?.kind === 'grid' &&
                          hoverDrag.target.page === currentPage && (() => {
                            const cs = hoverDrag.item.colSpan || 1;
                            const rs = hoverDrag.item.rowSpan || 1;
                            const minSide = Math.min(cs * homeCellPx, rs * homeCellPx);
                            return (
                              <div
                                className="pointer-events-none z-10 transition-all"
                                style={{
                                  gridColumn: `${hoverDrag.target.col + 1} / span ${cs}`,
                                  gridRow: `${hoverDrag.target.row + 1} / span ${rs}`,
                                  borderRadius: getCardRadiusPx(prefs.iconShape, minSide),
                                  backgroundColor: `${accentHex}24`,
                                  border: `1.5px solid ${accentHex}`,
                                }}
                              />
                            );
                          })()}

                        {prefs.homeItems
                          .filter((i) => !i.isDock && i.page === currentPage)
                          .map((item) => {
                            const cs = item.colSpan || 1;
                            const rs = item.rowSpan || 1;
                            const isMultiCell = cs > 1 || rs > 1;
                            const isHoveredSource = hoverDrag?.active && hoverDrag.item.id === item.id;
                            const minCardSide = Math.min(cs * homeCellPx, rs * homeCellPx);
                            const cardRadius = getCardRadiusPx(prefs.iconShape, minCardSide);
                            const rimWidth = Math.max(1, Number((minCardSide * 0.012).toFixed(2)));
                            return (
                              <div
                                key={item.id}
                                onPointerDown={(e) => startHomeOrDockHoverPress(e, item)}
                                onClick={() => {
                                  if (suppressNextClickRef.current) return;
                                  setLaunchToast(`Opened ${item.label}`);
                                }}
                                onContextMenu={(e) => {
                                  e.preventDefault();
                                  setContextHomeItem(item);
                                }}
                                title="Hold & drag to hover onto empty space · Right-click for App Size & Edit Icon"
                                className={`p-0 flex flex-col items-center transition-all cursor-grab active:cursor-grabbing touch-none ${
                                  isMultiCell ? 'justify-center overflow-hidden' : 'justify-start overflow-visible'
                                }`}
                                style={{
                                  gridColumn: `${item.col + 1} / span ${cs}`,
                                  gridRow: `${item.row + 1} / span ${rs}`,
                                  opacity: isHoveredSource ? 0.22 : 1,
                                }}
                              >
                                {isMultiCell ? (
                                  <div
                                    className="w-full h-full flex flex-col items-center justify-center shadow-md"
                                    style={{
                                      backgroundColor: '#151517',
                                      borderRadius: cardRadius,
                                      border: `${rimWidth}px solid rgba(255,255,255,0.28)`,
                                    }}
                                  >
                                    <div
                                      className="w-8 h-8 rounded-lg flex items-center justify-center"
                                      style={{ backgroundColor: item.customTint || '#3B82F6' }}
                                    >
                                      {renderAppGlyph(item.packageName, item.iconKey, 18)}
                                    </div>
                                    <span className="mt-1.5 text-[11px] font-medium tracking-[-0.02em] leading-none text-white/95 truncate max-w-[90%]">
                                      {item.label} ({cs}×{rs})
                                    </span>
                                  </div>
                                ) : (
                                  <>
                                    <div className="relative">
                                      <AppIconTile
                                        packageName={item.packageName}
                                        monogram={item.iconKey}
                                        accentHex={item.customTint || '#3B82F6'}
                                        shapeClass={shapeClass}
                                        sizePx={homeIconPx}
                                        borderRadiusPx={homeIconRadiusPx}
                                        customIconUrl={item.customIconUrl}
                                        iconPack={prefs.selectedIconPack}
                                      />
                                      {prefs.notificationBadgesEnabled &&
                                        item.packageName === 'com.google.android.gm' && (
                                          <span
                                            className="absolute -top-0.5 -right-0.5 w-3 h-3 rounded-full border border-black"
                                            style={{ backgroundColor: accentHex }}
                                          />
                                        )}
                                    </div>
                                    <span
                                      className="mt-[2px] mb-[4px] text-[11px] leading-none tracking-[-0.02em] text-white truncate max-w-full"
                                      style={{ textShadow: '0 1px 3px rgba(0,0,0,0.9)' }}
                                    >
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

                      {prefs.dockEnabled && (() => {
                        const visibleDock = prefs.homeItems
                          .filter((i) => i.isDock && i.id !== (hoverDrag?.active ? hoverDrag.item.id : undefined))
                          .sort((a, b) => a.col - b.col);
                        const dockTargetIdx =
                          hoverDrag?.active && hoverDrag.target?.kind === 'dock'
                            ? hoverDrag.target.insertIndex
                            : null;
                        const dockSlots: Array<{ kind: 'item'; item: HomeGridItem } | { kind: 'gap' }> =
                          visibleDock.map((item) => ({ kind: 'item', item }));
                        if (dockTargetIdx !== null) {
                          dockSlots.splice(Math.min(dockTargetIdx, dockSlots.length), 0, { kind: 'gap' });
                        }
                        const showDockChrome = !prefs.invisibleDock || dockTargetIdx !== null;
                        const dockRadius = getCardRadiusPx(prefs.iconShape, 64);
                        return (
                          <div
                            ref={dockRef}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              setEmptyMenuOpen(true);
                            }}
                            className={`flex items-center justify-center px-1.5 py-2 transition-all ${
                              showDockChrome ? 'backdrop-blur-md' : 'bg-transparent border border-transparent'
                            }`}
                            style={{
                              borderRadius: dockRadius,
                              ...(showDockChrome
                                ? {
                                    backgroundColor: '#151517',
                                    border: '1px solid rgba(255,255,255,0.28)',
                                  }
                                : {}),
                            }}
                          >
                            {dockSlots.length === 0 ? (
                              <div className="h-11 flex items-center justify-center text-[10px] text-white/45 px-4">
                                {hoverDrag?.active ? 'Drop onto Dock' : 'Symmetrical Dock'}
                              </div>
                            ) : (
                              dockSlots.map((slot, idx) =>
                                slot.kind === 'gap' ? (
                                  <div
                                    key={`dock-gap-${idx}`}
                                    style={{ width: `${100 / prefs.homeCols}%` }}
                                    className="h-11 flex items-center justify-center shrink-0"
                                  >
                                    <div
                                      className="border border-dashed"
                                      style={{
                                        width: dockIconPx,
                                        height: dockIconPx,
                                        borderRadius: dockIconRadiusPx,
                                        backgroundColor: `${accentHex}24`,
                                        borderColor: accentHex,
                                      }}
                                    />
                                  </div>
                                ) : (
                                  <div
                                    key={slot.item.id}
                                    onPointerDown={(e) => startHomeOrDockHoverPress(e, slot.item)}
                                    onClick={() => {
                                      if (suppressNextClickRef.current) return;
                                      setLaunchToast(`Opened ${slot.item.label}`);
                                    }}
                                    onContextMenu={(e) => {
                                      e.preventDefault();
                                      e.stopPropagation();
                                      setContextHomeItem(slot.item);
                                    }}
                                    style={{ width: `${100 / prefs.homeCols}%` }}
                                    className="h-11 flex items-center justify-center cursor-grab active:cursor-grabbing touch-none shrink-0 transition-transform"
                                  >
                                    <div className="relative">
                                      <AppIconTile
                                        packageName={slot.item.packageName}
                                        monogram={slot.item.iconKey}
                                        accentHex={slot.item.customTint || '#3B82F6'}
                                        shapeClass={shapeClass}
                                        sizePx={dockIconPx}
                                        borderRadiusPx={dockIconRadiusPx}
                                        customIconUrl={slot.item.customIconUrl}
                                        iconPack={prefs.selectedIconPack}
                                      />
                                      {prefs.notificationBadgesEnabled &&
                                        slot.item.packageName === 'com.google.android.apps.messaging' && (
                                          <span
                                            className="absolute -top-0.5 -right-0.5 w-3 h-3 rounded-full border border-black"
                                            style={{ backgroundColor: accentHex }}
                                          />
                                        )}
                                    </div>
                                  </div>
                                )
                              )
                            )}
                          </div>
                        );
                      })()}
                  </div>
                </div>

                {/* Animated 5-Column App Drawer (Swipe down to close + optional search) */}
                <div
                  className="absolute inset-0 z-10 flex flex-col"
                  style={{
                    opacity: drawerOpen ? 1 : 0,
                    transform: drawerOpen
                      ? 'translateY(0px) scale(1)'
                      : `translateY(${motionSpec.drawerShiftY}px) scale(${motionSpec.drawerScale})`,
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
                            onPointerDown={(e) => startDrawerAppHoverPress(e, app)}
                            onClick={() => {
                              if (suppressNextClickRef.current) return;
                              launchApp(app);
                            }}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              setContextApp(app);
                            }}
                            className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all touch-none"
                          >
                            <AppIconTile
                              packageName={app.packageName}
                              monogram={app.monogram}
                              accentHex={app.accentHex}
                              shapeClass={shapeClass}
                              sizeClass="w-10 h-10"
                              iconPack={prefs.selectedIconPack}
                            />
                            <span className="text-[10px] text-white/90 truncate max-w-[54px]">
                              {app.label}
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* All Public Apps (Standard order or Categories — completely hides Stealth apps) */}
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
                                  onPointerDown={(e) => startDrawerAppHoverPress(e, app)}
                                  onClick={() => {
                                    if (suppressNextClickRef.current) return;
                                    launchApp(app);
                                  }}
                                  onContextMenu={(e) => {
                                    e.preventDefault();
                                    setContextApp(app);
                                  }}
                                  title="Hold & drag to hover onto empty Home spot"
                                  className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all touch-none"
                                >
                                  <AppIconTile
                                    packageName={app.packageName}
                                    monogram={app.monogram}
                                    accentHex={app.accentHex}
                                    shapeClass={shapeClass}
                                    sizeClass="w-10 h-10"
                                    iconPack={prefs.selectedIconPack}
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
                          onPointerDown={(e) => startDrawerAppHoverPress(e, app)}
                          onClick={() => {
                            if (suppressNextClickRef.current) return;
                            launchApp(app);
                          }}
                          onContextMenu={(e) => {
                            e.preventDefault();
                            setContextApp(app);
                          }}
                          title="Hold & drag to hover onto empty Home spot"
                          className="flex flex-col items-center gap-1 py-1.5 rounded-xl hover:bg-white/10 active:scale-95 transition-all touch-none"
                        >
                          <AppIconTile
                            packageName={app.packageName}
                            monogram={app.monogram}
                            accentHex={app.accentHex}
                            shapeClass={shapeClass}
                            sizeClass="w-10 h-10"
                            iconPack={prefs.selectedIconPack}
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

                {/* Drawer App Long-Press Bottom Sheet (Hover onto empty space guidance + Pin shortcut) */}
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
                          iconPack={prefs.selectedIconPack}
                        />
                        <p className="text-sm font-bold text-white mt-2">{contextApp.label}</p>
                        <p className="text-[11px] text-neutral-400 mt-1">
                          Hold and drag the icon to hover it onto any empty Home or Dock spot.
                        </p>
                      </div>

                      <button
                        type="button"
                        onClick={() => {
                          const target = contextApp;
                          setContextApp(null);
                          setDrawerOpen(false);
                          simulateExternalPinRequest(target);
                        }}
                        className="w-full py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                      >
                        <ExternalLink className="w-3.5 h-3.5" />
                        Pin shortcut
                      </button>
                    </div>
                  </div>
                )}

                {/* Home Item Long-Press Bottom Sheet (App Size 85%–200%, Edit Icon, Remove) */}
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
                          sizePx={56}
                          borderRadiusPx={getIconRadiusPx(prefs.iconShape, 56)}
                          customIconUrl={contextHomeItem.customIconUrl}
                          iconPack={prefs.selectedIconPack}
                        />
                        <p className="text-sm font-bold text-white mt-2">{contextHomeItem.label}</p>
                        <p className="text-[11px] text-neutral-400">
                          {contextHomeItem.isDock
                            ? 'Dock · Hover icon onto any empty spot'
                            : `${contextHomeItem.colSpan || 1}×${contextHomeItem.rowSpan || 1} · Hover icon onto any empty spot`}
                        </p>
                      </div>

                      <div className="rounded-2xl bg-white/[0.05] px-3.5 py-2.5 space-y-1.5">
                        <div className="flex items-center justify-between text-[11px]">
                          <span className="font-semibold text-white">App Size</span>
                          <div className="flex items-center gap-2">
                            <span className="font-bold tabular-nums" style={{ color: accentHex }}>
                              {clampedAppSize}%
                            </span>
                            {clampedAppSize !== 100 && (
                              <button
                                type="button"
                                onClick={() => setPrefs((p) => ({ ...p, appSizePercent: 100 }))}
                                className="px-2 py-0.5 rounded-full bg-white/10 text-[10px] text-white"
                              >
                                Reset
                              </button>
                            )}
                          </div>
                        </div>
                        <input
                          type="range"
                          min={85}
                          max={200}
                          step={1}
                          value={clampedAppSize}
                          onChange={(e) =>
                            setPrefs((p) => ({ ...p, appSizePercent: Number(e.target.value) }))
                          }
                          className="w-full accent-white"
                          aria-label="App Size percentage"
                        />
                        <div className="flex justify-between text-[9px] text-neutral-500 tabular-nums">
                          <span>85%</span>
                          <span>100%</span>
                          <span>200%</span>
                        </div>
                      </div>

                      {contextHomeItem.type !== 'widget' && (
                        <div className="flex gap-2">
                          <input
                            ref={iconFileInputRef}
                            type="file"
                            accept="image/*"
                            className="hidden"
                            onChange={(e) => {
                              const file = e.target.files?.[0];
                              if (!file || !contextHomeItem) return;
                              const reader = new FileReader();
                              reader.onload = () => {
                                const dataUrl = typeof reader.result === 'string' ? reader.result : undefined;
                                if (!dataUrl) return;
                                const targetId = contextHomeItem.id;
                                setPrefs((prev) => ({
                                  ...prev,
                                  homeItems: prev.homeItems.map((it) =>
                                    it.id === targetId ? { ...it, customIconUrl: dataUrl } : it
                                  ),
                                }));
                                setContextHomeItem((prev) =>
                                  prev ? { ...prev, customIconUrl: dataUrl } : prev
                                );
                                setLaunchToast('Updated icon via Picker');
                              };
                              reader.readAsDataURL(file);
                              e.target.value = '';
                            }}
                          />
                          <button
                            type="button"
                            onClick={() => iconFileInputRef.current?.click()}
                            className="flex-1 py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                          >
                            <ImageIcon className="w-3.5 h-3.5" />
                            Edit icon
                          </button>
                          {contextHomeItem.customIconUrl && (
                            <button
                              type="button"
                              onClick={() => {
                                const targetId = contextHomeItem.id;
                                setPrefs((prev) => ({
                                  ...prev,
                                  homeItems: prev.homeItems.map((it) =>
                                    it.id === targetId ? { ...it, customIconUrl: undefined } : it
                                  ),
                                }));
                                setContextHomeItem((prev) =>
                                  prev ? { ...prev, customIconUrl: undefined } : prev
                                );
                                setLaunchToast('Restored default icon');
                              }}
                              className="px-4 py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-neutral-300 flex items-center justify-center gap-1.5"
                            >
                              <RefreshCw className="w-3.5 h-3.5" />
                              Reset
                            </button>
                          )}
                        </div>
                      )}

                      <button
                        type="button"
                        onClick={() => removeHomeItem(contextHomeItem.id)}
                        className="w-full py-2.5 rounded-full bg-[#272730] text-xs font-semibold text-white flex items-center justify-center gap-1.5"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        Remove
                      </button>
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

                {/* Dynamic PinActivity Confirmation Bottom Sheet (Strictly follows directed size, no resize overrides) */}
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
                        Follows the exact grid size directed by the shortcut app. Hold &amp; hover anytime to place on any empty spot.
                      </p>

                      <div className="my-4 flex items-center justify-center">
                        {pinReqCols > 1 || pinReqRows > 1 ? (() => {
                          const w = Math.min(200, pinReqCols * 48);
                          const h = Math.min(160, pinReqRows * 48);
                          const minSide = Math.min(w, h);
                          return (
                            <div
                              className="flex flex-col items-center justify-center shadow-lg transition-all"
                              style={{
                                width: w,
                                height: h,
                                borderRadius: getCardRadiusPx(prefs.iconShape, minSide),
                                backgroundColor: '#151517',
                                border: `${Math.max(1, Number((minSide * 0.012).toFixed(2)))}px solid rgba(255,255,255,0.28)`,
                              }}
                            >
                              <div
                                className="w-8 h-8 rounded-lg flex items-center justify-center"
                                style={{ backgroundColor: pendingPinRequest.customTint || '#3B82F6' }}
                              >
                                {renderAppGlyph(pendingPinRequest.packageName, pendingPinRequest.iconKey, 18)}
                              </div>
                              <span className="mt-1.5 text-[11px] font-semibold text-white/95">
                                {pinReqCols}×{pinReqRows}
                              </span>
                            </div>
                          );
                        })() : (
                          <AppIconTile
                            packageName={pendingPinRequest.packageName}
                            monogram={pendingPinRequest.iconKey}
                            accentHex={pendingPinRequest.customTint || '#3B82F6'}
                            shapeClass={shapeClass}
                            sizePx={homeIconPx}
                            borderRadiusPx={homeIconRadiusPx}
                          />
                        )}
                      </div>

                      <p className="text-sm font-semibold text-white">{pendingPinRequest.shortcutId}</p>
                      <span className="mt-1.5 mb-4 px-3 py-1 rounded-full bg-white/10 text-[11px] font-medium text-neutral-300 tabular-nums">
                        Directed size · {pinReqCols} × {pinReqRows}
                      </span>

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
                          className="flex-[1.5] py-3 rounded-full text-xs font-bold"
                          style={{ backgroundColor: accentHex, color: accentBtnText }}
                        >
                          Confirm
                        </button>
                      </div>
                    </div>
                  </div>
                )}

                {/* Floating Hover Drag Preview Overlay */}
                {hoverDrag?.active && phoneScreenRef.current && (() => {
                  const screenRect = phoneScreenRef.current.getBoundingClientRect();
                  const left = hoverDrag.clientX - screenRect.left;
                  const top = hoverDrag.clientY - screenRect.top;
                  const cs = hoverDrag.item.colSpan || 1;
                  const rs = hoverDrag.item.rowSpan || 1;
                  const isMulti = cs > 1 || rs > 1;
                  return (
                    <div
                      className="pointer-events-none absolute z-50"
                      style={{
                        left,
                        top,
                        transform: 'translate(-50%, -50%) scale(1.12)',
                      }}
                    >
                      {isMulti ? (() => {
                        const w = Math.min(200, cs * homeCellPx);
                        const h = Math.min(180, rs * homeCellPx);
                        const minSide = Math.min(w, h);
                        return (
                          <div
                            className="flex flex-col items-center justify-center shadow-2xl"
                            style={{
                              width: w,
                              height: h,
                              borderRadius: getCardRadiusPx(prefs.iconShape, minSide),
                              backgroundColor: '#151517',
                              border: `${Math.max(1, Number((minSide * 0.012).toFixed(2)))}px solid rgba(255,255,255,0.28)`,
                            }}
                          >
                            <div
                              className="w-8 h-8 rounded-lg flex items-center justify-center"
                              style={{ backgroundColor: hoverDrag.item.customTint || '#3B82F6' }}
                            >
                              {renderAppGlyph(hoverDrag.item.packageName, hoverDrag.item.iconKey, 18)}
                            </div>
                            <span className="mt-1.5 text-[11px] font-semibold text-white">
                              {hoverDrag.item.label} ({cs}×{rs})
                            </span>
                          </div>
                        );
                      })() : (
                        <div className="flex flex-col items-center drop-shadow-2xl">
                          <AppIconTile
                            packageName={hoverDrag.item.packageName}
                            monogram={hoverDrag.item.iconKey}
                            accentHex={hoverDrag.item.customTint || '#3B82F6'}
                            shapeClass={shapeClass}
                            sizePx={homeIconPx}
                            borderRadiusPx={homeIconRadiusPx}
                            customIconUrl={hoverDrag.item.customIconUrl}
                            iconPack={prefs.selectedIconPack}
                          />
                          <span
                            className="mt-[2px] mb-[4px] text-[11px] leading-none tracking-[-0.02em] font-medium text-white"
                            style={{ textShadow: '0 1px 3px rgba(0,0,0,0.9)' }}
                          >
                            {hoverDrag.item.label}
                          </span>
                        </div>
                      )}
                    </div>
                  );
                })()}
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
                      onClick={() => {
                        if (settingsRoute === 'stealth') {
                          setSettingsVaultUnlocked(false);
                          setStealthAddOpen(false);
                          setSettingsRoute('menu');
                        } else if (settingsRoute === 'script' || settingsRoute === 'print') {
                          if (settingsVaultUnlocked) {
                            setSettingsRoute('stealth');
                          } else {
                            setSettingsRoute('menu');
                          }
                        } else {
                          setSettingsRoute('menu');
                        }
                      }}
                      className="flex items-center gap-2 text-xs font-semibold text-white hover:opacity-80"
                    >
                      <ArrowLeft className="w-4 h-4" />
                      <span>
                        {settingsRoute === 'home_pins'
                          ? 'Home & Pins'
                          : settingsRoute === 'look'
                          ? 'Settings'
                          : settingsRoute === 'script'
                          ? 'Script'
                          : settingsRoute === 'print'
                          ? 'Print'
                          : settingsRoute === 'stealth'
                          ? 'Stealth'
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
                              Backup &amp; updates
                            </p>
                          </button>
                        </div>

                        {/* Only show Default Setup card if Fluix is NOT yet set as default Home */}
                        {!prefs.isDefaultLauncher && (
                          <button
                            type="button"
                            onClick={() => {
                              setPrefs((p) => ({ ...p, isDefaultLauncher: true }));
                              setScreen('home');
                            }}
                            className="w-full flex items-center gap-3 px-3.5 py-3 rounded-[20px] bg-gradient-to-b from-[#16161C] to-[#0B0B0E] border border-white/[0.11] hover:border-white/20 active:scale-[0.98] transition-all text-left"
                          >
                            <div className="w-9 h-9 rounded-[11px] bg-[#1F1F26] border border-white/[0.08] flex items-center justify-center shrink-0">
                              <PlusSquare className="w-4 h-4 text-white" />
                            </div>
                            <div className="flex-1 min-w-0">
                              <p className="text-[13px] font-semibold text-white">Set Default Home</p>
                              <p className="text-[11px] text-neutral-400 truncate">
                                Enable Fluix Home
                              </p>
                            </div>
                            <ChevronRight className="w-4 h-4 text-neutral-500 shrink-0" />
                          </button>
                        )}
                      </div>
                    </div>
                  )}

                  {settingsRoute === 'home_pins' && (
                    <div className="space-y-2.5">
                      {!prefs.isDefaultLauncher && (
                        <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-3">
                          <p className="text-xs font-semibold text-white">Default Home App</p>
                          <p className="text-[11px] text-neutral-400 leading-relaxed">
                            Set Fluix as your default Home app so Android enables shortcut &amp; widget pinning.
                          </p>
                          <button
                            type="button"
                            onClick={() =>
                              setPrefs((p) => ({ ...p, isDefaultLauncher: true }))
                            }
                            className="w-full py-2.5 rounded-full text-xs font-semibold active:scale-95 transition-transform"
                            style={{
                              backgroundColor: '#E4E4E7',
                              color: '#000',
                            }}
                          >
                            Set as default launcher
                          </button>
                        </div>
                      )}

                      <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-2">
                        <div className="flex items-center justify-between gap-2">
                          <div>
                            <p className="text-xs font-semibold text-white">Allow pinning to Home</p>
                            <p className="text-[11px] text-neutral-400">Accept shortcuts &amp; widgets at exact size</p>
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
                        {prefs.dockEnabled && (
                          <div className="flex items-center justify-between">
                            <div>
                              <span className="text-[11px] text-neutral-200 block">Invisible Dock</span>
                              <span className="text-[9px] text-neutral-400 block">Removes outline &amp; background</span>
                            </div>
                            <button
                              type="button"
                              onClick={() => setPrefs((p) => ({ ...p, invisibleDock: !p.invisibleDock }))}
                              className={`px-2 py-0.5 rounded-md text-[11px] font-medium ${
                                prefs.invisibleDock ? 'bg-white text-black' : 'bg-neutral-800 text-neutral-400'
                              }`}
                            >
                              {prefs.invisibleDock ? 'On' : 'Off'}
                            </button>
                          </div>
                        )}
                        <div className="pt-1 border-t border-white/10 space-y-1">
                          <div className="flex items-center justify-between text-[11px]">
                            <span className="text-neutral-200">App Size</span>
                            <div className="flex items-center gap-1.5">
                              <span className="font-semibold tabular-nums" style={{ color: accentHex }}>
                                {clampedAppSize}%
                              </span>
                              {clampedAppSize !== 100 && (
                                <button
                                  type="button"
                                  onClick={() => setPrefs((p) => ({ ...p, appSizePercent: 100 }))}
                                  className="px-1.5 py-0.5 rounded bg-white/10 text-[9px] text-white"
                                >
                                  Reset
                                </button>
                              )}
                            </div>
                          </div>
                          <input
                            type="range"
                            min={85}
                            max={200}
                            step={1}
                            value={clampedAppSize}
                            onChange={(e) =>
                              setPrefs((p) => ({ ...p, appSizePercent: Number(e.target.value) }))
                            }
                            className="w-full accent-white"
                            aria-label="Settings App Size"
                          />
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
                                {selected && (
                                  <Check
                                    className="w-3.5 h-3.5"
                                    style={{ color: sw.sat === 0 ? '#000' : '#fff' }}
                                  />
                                )}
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
                                color: active ? accentBtnText : '#E4E4E7',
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
                                color: active ? accentBtnText : '#E4E4E7',
                              }}
                            >
                              {sh.charAt(0).toUpperCase() + sh.slice(1)}
                            </button>
                          );
                        })}
                      </div>

                      <div className="pt-2 border-t border-white/10 space-y-2">
                        <div className="flex items-center justify-between">
                          <span className="text-xs font-semibold text-white">Icon Pack</span>
                          <span className="text-[10px] text-neutral-400">Icon Pack Studio ready</span>
                        </div>
                        <div className="space-y-1.5">
                          {ICON_PACK_OPTIONS.map((pack) => {
                            const selected = prefs.selectedIconPack === pack.id;
                            return (
                              <button
                                key={pack.id || 'default'}
                                type="button"
                                onClick={() =>
                                  setPrefs((p) => ({ ...p, selectedIconPack: pack.id }))
                                }
                                className="w-full flex items-center justify-between px-3 py-2 rounded-xl border text-left transition-colors"
                                style={{
                                  backgroundColor: selected ? 'rgba(255,255,255,0.08)' : '#1B1B22',
                                  borderColor: selected ? accentHex : 'rgba(255,255,255,0.08)',
                                }}
                              >
                                <div className="min-w-0">
                                  <p className="text-[11px] font-medium text-white truncate">
                                    {pack.name}
                                  </p>
                                  <p className="text-[9.5px] text-neutral-400 truncate">
                                    {pack.desc}
                                  </p>
                                </div>
                                {selected && (
                                  <Check className="w-3.5 h-3.5 shrink-0" style={{ color: accentHex }} />
                                )}
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Screen 1 of 3: Script Screen (Password setup / unlock) */}
                  {settingsRoute === 'script' && (
                    <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-4">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <Lock className="w-4 h-4" style={{ color: accentHex }} />
                          <p className="text-xs font-semibold text-white">Script</p>
                        </div>
                        <button
                          type="button"
                          onClick={() => {
                            setStealthError('');
                            setSettingsRoute('print');
                          }}
                          className="px-2.5 py-1 rounded-full bg-white/10 text-[10px] text-white"
                        >
                          Print Screen
                        </button>
                      </div>

                      {!prefs.stealthScriptSet ? (
                        <div className="rounded-2xl bg-[#101016] border border-white/10 px-4 py-4 space-y-3">
                          <p className="text-sm font-bold text-white text-center">Add password</p>
                          <p className="text-[11px] text-neutral-400 text-center">
                            Set up Script (4+ characters) to unlock Stealth.
                          </p>
                          <input
                            type="password"
                            value={scriptSetupInput}
                            onChange={(e) => {
                              setScriptSetupInput(e.target.value);
                              setStealthError('');
                            }}
                            placeholder="New script (e.g. 1234)"
                            className="w-full px-3 py-2 rounded-xl bg-black/60 border border-white/20 text-center text-xs text-white placeholder:text-neutral-500 focus:outline-none"
                          />
                          {stealthError && (
                            <p className="text-[11px] text-rose-400 text-center">{stealthError}</p>
                          )}
                          <button
                            type="button"
                            onClick={() => {
                              if (scriptSetupInput.trim().length < 4) {
                                setStealthError('Enter at least 4 characters');
                                return;
                              }
                              setPrefs((p) => ({ ...p, stealthScriptSet: true }));
                              setScriptSetupInput('');
                              setSettingsVaultUnlocked(true);
                              setSettingsRoute(prefs.stealthPrintSet ? 'stealth' : 'print');
                              setLaunchToast('Script saved');
                            }}
                            className="w-full py-2.5 rounded-full text-xs font-semibold"
                            style={{ backgroundColor: accentHex, color: accentBtnText }}
                          >
                            Save Script
                          </button>
                        </div>
                      ) : (
                        <div className="rounded-2xl bg-[#101016] border border-white/10 px-4 py-4 space-y-4">
                          <p className="text-base font-bold text-white text-center tracking-tight">
                            Script
                          </p>
                          <input
                            type="password"
                            value={settingsPassInput}
                            onChange={(e) => {
                              const val = e.target.value;
                              setSettingsPassInput(val);
                              setStealthError('');
                              if (val === '1234') {
                                setSettingsVaultUnlocked(true);
                                setSettingsPassInput('');
                                setSettingsRoute('stealth');
                              }
                            }}
                            onKeyDown={(e) => {
                              if (e.key === 'Enter') {
                                if (settingsPassInput === '1234' || settingsPassInput.length >= 4) {
                                  setSettingsVaultUnlocked(true);
                                  setSettingsPassInput('');
                                  setSettingsRoute('stealth');
                                } else {
                                  setStealthError('Incorrect script (try 1234)');
                                }
                              }
                            }}
                            placeholder="1234"
                            className="w-full bg-transparent text-center text-sm text-white placeholder:text-neutral-600 border-b border-white/45 focus:border-white focus:outline-none pb-1"
                          />
                          {stealthError && (
                            <p className="text-[11px] text-rose-400 text-center">{stealthError}</p>
                          )}
                          <button
                            type="button"
                            onClick={() => {
                              if (settingsPassInput === '1234' || settingsPassInput.length >= 4) {
                                setSettingsVaultUnlocked(true);
                                setSettingsPassInput('');
                                setSettingsRoute('stealth');
                              } else {
                                setStealthError('Incorrect script (try 1234)');
                              }
                            }}
                            className="w-full py-2 rounded-full text-xs font-semibold"
                            style={{ backgroundColor: accentHex, color: accentBtnText }}
                          >
                            Unlock Stealth
                          </button>
                        </div>
                      )}
                    </div>
                  )}

                  {/* Screen 2 of 3: Print Screen (Fingerprint setup & verification) */}
                  {settingsRoute === 'print' && (
                    <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-4">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <Fingerprint className="w-4 h-4" style={{ color: accentHex }} />
                          <p className="text-xs font-semibold text-white">Print</p>
                        </div>
                        <button
                          type="button"
                          onClick={() => {
                            setStealthError('');
                            setSettingsRoute('script');
                          }}
                          className="px-2.5 py-1 rounded-full bg-white/10 text-[10px] text-white"
                        >
                          Script Screen
                        </button>
                      </div>

                      <div className="rounded-2xl bg-[#101016] border border-white/10 px-4 py-5 flex flex-col items-center text-center space-y-3">
                        <button
                          type="button"
                          onClick={() => {
                            if (!prefs.stealthPrintSet) {
                              setPrefs((p) => ({ ...p, stealthPrintSet: true }));
                              setLaunchToast('Print configured');
                            }
                            setSettingsVaultUnlocked(true);
                            setSettingsRoute('stealth');
                          }}
                          className="w-14 h-14 rounded-full border-2 border-white flex items-center justify-center hover:bg-white/10 active:scale-95 transition-all"
                          aria-label="Print fingerprint action"
                        >
                          <Fingerprint className="w-7 h-7 text-white" />
                        </button>
                        <div>
                          <p className="text-sm font-bold text-white">
                            {prefs.stealthPrintSet ? 'Verify Print' : 'Add fingerprint'}
                          </p>
                          <p className="text-[11px] text-neutral-400 mt-0.5">
                            {prefs.stealthPrintSet
                              ? 'Tap circle to verify biometric Print and open Stealth.'
                              : 'Enable fingerprint Print access for Stealth.'}
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => {
                            setPrefs((p) => ({ ...p, stealthPrintSet: !p.stealthPrintSet }));
                          }}
                          className="px-3 py-1 rounded-full border border-white/15 text-[10px] text-neutral-300 hover:bg-white/10"
                        >
                          {prefs.stealthPrintSet ? 'Disable Print' : 'Enable Print'}
                        </button>
                      </div>
                    </div>
                  )}

                  {/* Screen 3 of 3: Stealth Screen (Private app lock container) */}
                  {settingsRoute === 'stealth' && (
                    <div className="rounded-[20px] bg-[#141418] border border-white/10 p-4 space-y-3">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <Lock className="w-4 h-4" style={{ color: accentHex }} />
                          <p className="text-xs font-semibold text-white">Stealth</p>
                        </div>
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => setSettingsRoute('script')}
                            className="px-2 py-1 rounded-full bg-white/10 text-[10px] text-white"
                          >
                            Script
                          </button>
                          <button
                            type="button"
                            onClick={() => setSettingsRoute('print')}
                            className="px-2 py-1 rounded-full bg-white/10 text-[10px] text-white"
                          >
                            Print
                          </button>
                          {settingsVaultUnlocked && (
                            <button
                              type="button"
                              onClick={() => {
                                setSettingsVaultUnlocked(false);
                                setSettingsPassInput('');
                                setStealthAddOpen(false);
                                setSettingsRoute('script');
                              }}
                              className="px-2.5 py-1 rounded-full bg-white/10 text-[10px] text-white"
                            >
                              Lock
                            </button>
                          )}
                        </div>
                      </div>

                      {!settingsVaultUnlocked ? (
                        <div className="rounded-2xl bg-[#101016] border border-white/10 p-4 text-center space-y-3">
                          <p className="text-xs text-neutral-300">Stealth is locked.</p>
                          <div className="flex gap-2">
                            <button
                              type="button"
                              onClick={() => setSettingsRoute('script')}
                              className="flex-1 py-2 rounded-full bg-white/10 text-[11px] font-semibold text-white"
                            >
                              Open Script
                            </button>
                            <button
                              type="button"
                              onClick={() => setSettingsRoute('print')}
                              className="flex-1 py-2 rounded-full text-[11px] font-semibold"
                              style={{ backgroundColor: accentHex, color: accentBtnText }}
                            >
                              Open Print
                            </button>
                          </div>
                        </div>
                      ) : (
                        <div className="space-y-2.5">
                          {privateApps.length === 0 ? (
                            <p className="text-[11px] text-neutral-400">
                              No apps in Stealth yet. Tap below to add apps.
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
                                    iconPack={prefs.selectedIconPack}
                                  />
                                  <span className="text-xs text-white truncate">{app.label}</span>
                                </button>
                                <button
                                  type="button"
                                  onClick={() => togglePrivatePackage(app.packageName)}
                                  className="p-1 text-neutral-400 hover:text-white"
                                  title="Restore to Drawer"
                                >
                                  <X className="w-3.5 h-3.5" />
                                </button>
                              </div>
                            ))
                          )}

                          <button
                            type="button"
                            onClick={() => setStealthAddOpen((v) => !v)}
                            className="w-full py-2 rounded-full border border-white/15 text-[11px] text-white hover:bg-white/10"
                          >
                            {stealthAddOpen ? 'Done picking apps' : 'Add app to Stealth'}
                          </button>

                          {stealthAddOpen && (
                            <div className="space-y-1.5 max-h-44 overflow-y-auto no-scrollbar">
                              {nonPrivateApps
                                .filter((a) => a.packageName !== 'com.fluix.launcher')
                                .map((app) => (
                                  <button
                                    key={app.packageName}
                                    type="button"
                                    onClick={() => togglePrivatePackage(app.packageName)}
                                    className="w-full flex items-center gap-2.5 px-2.5 py-1.5 rounded-xl bg-white/[0.04] hover:bg-white/[0.09] text-left"
                                  >
                                    <AppIconTile
                                      packageName={app.packageName}
                                      monogram={app.monogram}
                                      accentHex={app.accentHex}
                                      shapeClass={shapeClass}
                                      sizeClass="w-6 h-6"
                                      iconPack={prefs.selectedIconPack}
                                    />
                                    <span className="text-[11px] text-white flex-1 truncate">{app.label}</span>
                                    <Lock className="w-3 h-3" style={{ color: accentHex }} />
                                  </button>
                                ))}
                            </div>
                          )}

                          <div className="pt-2 border-t border-white/10 flex gap-1.5">
                            <button
                              type="button"
                              onClick={() =>
                                setPrefs((p) => ({ ...p, stealthScriptSet: !p.stealthScriptSet }))
                              }
                              className="flex-1 py-1.5 rounded-lg bg-white/[0.06] text-[10px] text-neutral-300"
                            >
                              {prefs.stealthScriptSet ? 'Clear Script' : 'Script Set'}
                            </button>
                            <button
                              type="button"
                              onClick={() =>
                                setPrefs((p) => ({ ...p, stealthPrintSet: !p.stealthPrintSet }))
                              }
                              className="flex-1 py-1.5 rounded-lg bg-white/[0.06] text-[10px] text-neutral-300"
                            >
                              {prefs.stealthPrintSet ? 'Clear Print' : 'Print Set'}
                            </button>
                          </div>
                        </div>
                      )}
                    </div>
                  )}

                  {settingsRoute === 'others' && (
                    <>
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
                              className="w-full py-1.5 rounded-full text-[11px] font-semibold"
                              style={{ backgroundColor: accentHex, color: accentBtnText }}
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
                          <p className="text-[11px] text-neutral-300">Checking GitHub releases...</p>
                        )}
                        {updateStatus === 'uptodate' && (
                          <p className="text-[11px]" style={{ color: accentHex }}>
                            Up to date · Latest build installed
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
                            Update downloaded! Tap Install to apply inside Fluix.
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
                            className="w-full py-2 rounded-full text-[11px] font-semibold flex items-center justify-center gap-1.5"
                            style={{ backgroundColor: accentHex, color: accentBtnText }}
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
                              setLaunchToast('Installed via PackageInstaller session');
                            }}
                            className="w-full py-2 rounded-full text-[11px] font-semibold flex items-center justify-center gap-1.5"
                            style={{ backgroundColor: accentHex, color: accentBtnText }}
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

            {/* Simulated Heads-Up Notification Banner (branches on Script / Print setup) */}
            {stealthNotifOpen && (() => {
              const needsScript = !prefs.stealthScriptSet;
              const needsPrint = prefs.stealthScriptSet && !prefs.stealthPrintSet;
              const notifTitle = needsScript
                ? 'Add password'
                : needsPrint
                ? 'Add fingerprint'
                : 'Stealth';
              const notifSub = needsScript
                ? 'Tap to set up Script password'
                : needsPrint
                ? 'Script ready · tap to add Print'
                : 'Tap to enter Script or Print';
              return (
                <div className="absolute top-9 inset-x-3 z-50 rounded-2xl bg-[#191921]/95 border border-white/15 shadow-2xl p-3 backdrop-blur-xl space-y-2.5">
                  <div
                    onClick={() => {
                      setStealthNotifOpen(false);
                      setStealthError('');
                      setSettingsRoute(needsPrint && !needsScript ? 'print' : 'script');
                      setScreen('settings');
                    }}
                    className="flex items-center justify-between cursor-pointer"
                  >
                    <div className="flex items-center gap-2">
                      <div
                        className="w-6 h-6 rounded-lg flex items-center justify-center"
                        style={{ backgroundColor: accentHex }}
                      >
                        <Lock className="w-3 h-3" color={prefs.accentSaturation <= 1 ? '#000' : '#fff'} />
                      </div>
                      <div>
                        <p className="text-xs font-bold text-white leading-none">{notifTitle}</p>
                        <p className="text-[10px] text-neutral-400 mt-0.5">{notifSub}</p>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setStealthNotifOpen(false);
                      }}
                      className="p-1 text-neutral-400 hover:text-white"
                    >
                      <X className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  {!needsScript && (
                    <div className="flex items-center gap-1.5 pt-1 border-t border-white/10">
                      <input
                        type="password"
                        value={stealthNotifScript}
                        onChange={(e) => {
                          const val = e.target.value;
                          setStealthNotifScript(val);
                          if (val === '1234') {
                            setStealthNotifOpen(false);
                            setStealthNotifScript('');
                            setSettingsVaultUnlocked(true);
                            setSettingsRoute('stealth');
                            setScreen('settings');
                            setLaunchToast('Stealth verified');
                          }
                        }}
                        placeholder="Script (1234)..."
                        className="flex-1 px-2.5 py-1.5 rounded-lg bg-black/70 border border-white/10 text-[11px] text-white placeholder:text-neutral-500 focus:outline-none"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          setStealthNotifOpen(false);
                          setStealthNotifScript('');
                          setSettingsRoute('print');
                          setScreen('settings');
                        }}
                        className="px-2.5 py-1.5 rounded-lg bg-white/10 text-[11px] font-medium text-white hover:bg-white/20"
                      >
                        {needsPrint ? 'Add fingerprint' : 'Print'}
                      </button>
                    </div>
                  )}
                </div>
              );
            })()}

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
                Test hover-and-place onto empty Home spots, symmetrical &amp; invisible Dock, 85–200% App Size, and exact icon-changer PinActivity sizes.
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
                Follows the exact 1×1, 2×1, 2×2, 4×1, 4×2, or 2×4 span directed by the external widget/shortcut maker with 0dp host padding.
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2 shrink-0">
              {([
                [1, 1],
                [2, 1],
                [2, 2],
                [4, 1],
                [4, 2],
                [2, 4],
              ] as const).map(([c, r], idx) => (
                <button
                  key={`${c}x${r}`}
                  type="button"
                  onClick={() => {
                    setScreen('home');
                    setDrawerOpen(false);
                    simulateExternalPinRequest(apps[Math.floor(Math.random() * 6)], c, r);
                  }}
                  className={
                    idx === 0
                      ? 'px-3 py-2 rounded-xl bg-neutral-950 text-white text-xs font-medium hover:bg-neutral-800 transition-colors whitespace-nowrap'
                      : 'px-3 py-2 rounded-xl bg-neutral-100 border border-neutral-300 text-neutral-900 text-xs font-medium hover:bg-neutral-200 transition-colors whitespace-nowrap'
                  }
                >
                  Send {c}×{r} Pin
                </button>
              ))}
            </div>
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
              <span className="text-neutral-500 block">App Size</span>
              <span className="font-medium text-neutral-900 tabular-nums mt-0.5 block">
                {clampedAppSize}%
              </span>
            </div>
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Invisible Dock</span>
              <span className="font-medium text-neutral-900 mt-0.5 block">
                {prefs.invisibleDock ? 'On' : 'Off'}
              </span>
            </div>
            <div className="p-3 rounded-xl bg-neutral-50 border border-neutral-200/80">
              <span className="text-neutral-500 block">Home Grid</span>
              <span className="font-medium text-neutral-900 tabular-nums mt-0.5 block">
                {prefs.homeCols} × {prefs.homeRows}
              </span>
            </div>
          </div>

          <pre className="p-4 rounded-xl bg-neutral-950 text-neutral-200 font-mono text-[11px] leading-relaxed overflow-x-auto max-h-60">
            {JSON.stringify(
              {
                selectedIconPackPackage: prefs.selectedIconPack || 'System Default',
                shortcutPinningEnabled: prefs.shortcutPinningEnabled,
                appSizePercent: clampedAppSize,
                invisibleDock: prefs.invisibleDock,
                animStyle: prefs.animStyle,
                animIntensity: prefs.animIntensity,
                lightweightMode: prefs.lightweightMode,
                accentHex,
                drawerAlpha: prefs.drawerAlpha,
                drawerBlur: prefs.drawerBlur,
                iconShape: prefs.iconShape,
                homeItems: prefs.homeItems.map((i) => ({
                  id: i.id,
                  type: i.type,
                  label: i.label,
                  row: i.row,
                  col: i.col,
                  colSpan: i.colSpan,
                  rowSpan: i.rowSpan,
                  isDock: i.isDock,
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
