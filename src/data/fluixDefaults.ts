import { AndroidAppItem, FluixPrefs, RoadmapFeature, TimeBucket, WallpaperId } from '../types/fluix';

export const WALLPAPERS: Record<
  WallpaperId,
  { id: WallpaperId; label: string; src?: string; bgClass: string }
> = {
  alpine: {
    id: 'alpine',
    label: 'Alpine Mist',
    src: '/src/assets/images/wallpaper_alpine_mist_1796028084953.jpg',
    bgClass: 'bg-slate-900',
  },
  concrete: {
    id: 'concrete',
    label: 'Concrete Light',
    src: '/src/assets/images/wallpaper_monochrome_architecture_1796028084845.jpg',
    bgClass: 'bg-neutral-800',
  },
  oled: {
    id: 'oled',
    label: 'Pure OLED',
    bgClass: 'bg-black',
  },
};

export const INITIAL_APPS: AndroidAppItem[] = [
  { packageName: 'com.android.calculator2', label: 'Calculator', category: 'Tools', monogram: 'Ca', accentHex: '#F97316' },
  { packageName: 'com.android.camera2', label: 'Camera', category: 'Media', monogram: 'Cm', accentHex: '#3B82F6' },
  { packageName: 'com.google.android.deskclock', label: 'Clock', category: 'Tools', monogram: 'Cl', accentHex: '#14B8A6' },
  { packageName: 'com.android.contacts', label: 'Contacts', category: 'People', monogram: 'Co', accentHex: '#2563EB' },
  { packageName: 'com.android.documentsui', label: 'Files', category: 'System', monogram: 'Fi', accentHex: '#F59E0B' },
  { packageName: 'com.fluix.launcher', label: 'Fluix', category: 'Launcher', monogram: '★', accentHex: '#FFFFFF' },
  { packageName: 'com.google.android.apps.photos', label: 'Gallery', category: 'Media', monogram: 'Ga', accentHex: '#EC4899' },
  { packageName: 'com.github.android', label: 'GitHub', category: 'Dev', monogram: 'Gh', accentHex: '#334155' },
  { packageName: 'com.google.android.gm', label: 'Mail', category: 'Comms', monogram: 'Ma', accentHex: '#EF4444' },
  { packageName: 'com.google.android.apps.maps', label: 'Maps', category: 'Travel', monogram: 'Mp', accentHex: '#10B981' },
  { packageName: 'com.google.android.apps.messaging', label: 'Messages', category: 'Comms', monogram: 'Ms', accentHex: '#0EA5E9' },
  { packageName: 'org.mozilla.firefox', label: 'Browser', category: 'Web', monogram: 'Br', accentHex: '#EA580C' },
  { packageName: 'md.obsidian', label: 'Notes', category: 'Productivity', monogram: 'No', accentHex: '#8B5CF6' },
  { packageName: 'com.android.dialer', label: 'Phone', category: 'Comms', monogram: 'Ph', accentHex: '#22C55E' },
  { packageName: 'com.android.settings', label: 'Settings', category: 'System', monogram: 'Se', accentHex: '#64748B' },
  { packageName: 'org.thoughtcrime.securesms', label: 'Signal', category: 'Private', monogram: 'Si', accentHex: '#2563EB' },
  { packageName: 'com.spotify.music', label: 'Music', category: 'Media', monogram: 'Mu', accentHex: '#1DB954' },
  { packageName: 'com.termux', label: 'Terminal', category: 'Dev', monogram: '>_', accentHex: '#0F172A' },
  { packageName: 'com.authenticator.vault', label: 'Vault 2FA', category: 'Security', monogram: 'Va', accentHex: '#4F46E5' },
  { packageName: 'com.bank.mobile', label: 'Ledger', category: 'Finance', monogram: 'Le', accentHex: '#EAB308' },
];

export const DEFAULT_PREFS: FluixPrefs = {
  isDefaultLauncher: true,
  shortcutPinningEnabled: true,
  homeCols: 4,
  homeRows: 6,
  homePageCount: 2,
  defaultHomePage: 0,
  dockEnabled: true,
  invisibleDock: false,
  appSizePercent: 100,
  notificationBadgesEnabled: true,
  contactsSearchEnabled: true,
  swipeDownAction: 'notifications',
  drawerGrouping: 'flat',
  animStyle: 'fluid',
  animIntensity: 1.0,
  lightweightMode: false,
  accentHue: 210,
  accentSaturation: 0,
  drawerAlpha: 0.84,
  drawerBlur: 22,
  iconShape: 'squircle',
  privatePackages: ['org.thoughtcrime.securesms', 'com.authenticator.vault', 'com.bank.mobile'],
  hiddenPackages: [],
  recentPackages: ['com.google.android.gm', 'org.mozilla.firefox', 'com.spotify.music', 'md.obsidian'],
  selectedIconPack: '',
  stealthScriptSet: true,
  stealthPrintSet: true,
  homeItems: [
    {
      id: 'dock:com.android.dialer',
      type: 'app',
      packageName: 'com.android.dialer',
      label: 'Phone',
      iconKey: 'Ph',
      customTint: '#22C55E',
      page: 0,
      row: 0,
      col: 0,
      colSpan: 1,
      rowSpan: 1,
      isDock: true,
    },
    {
      id: 'dock:com.google.android.apps.messaging',
      type: 'app',
      packageName: 'com.google.android.apps.messaging',
      label: 'Messages',
      iconKey: 'Ms',
      customTint: '#0EA5E9',
      page: 0,
      row: 0,
      col: 1,
      colSpan: 1,
      rowSpan: 1,
      isDock: true,
    },
    {
      id: 'dock:org.mozilla.firefox',
      type: 'app',
      packageName: 'org.mozilla.firefox',
      label: 'Browser',
      iconKey: 'Br',
      customTint: '#EA580C',
      page: 0,
      row: 0,
      col: 2,
      colSpan: 1,
      rowSpan: 1,
      isDock: true,
    },
    {
      id: 'dock:com.android.camera2',
      type: 'app',
      packageName: 'com.android.camera2',
      label: 'Camera',
      iconKey: 'Cm',
      customTint: '#3B82F6',
      page: 0,
      row: 0,
      col: 3,
      colSpan: 1,
      rowSpan: 1,
      isDock: true,
    },
  ],
  pinnedShortcuts: [],
  usageCounts: {
    night: {
      'com.google.android.deskclock': 18,
      'md.obsidian': 14,
      'com.spotify.music': 12,
      'org.mozilla.firefox': 9,
    },
    morning: {
      'com.google.android.gm': 24,
      'com.google.android.apps.messaging': 19,
      'md.obsidian': 15,
      'com.spotify.music': 13,
      'org.mozilla.firefox': 11,
    },
    afternoon: {
      'com.github.android': 22,
      'com.termux': 19,
      'com.google.android.apps.maps': 14,
      'com.android.camera2': 11,
    },
    evening: {
      'com.spotify.music': 25,
      'com.google.android.apps.photos': 16,
      'org.mozilla.firefox': 14,
      'md.obsidian': 12,
    },
  },
};

export const TIME_BUCKETS: { id: TimeBucket; label: string; hours: string }[] = [
  { id: 'morning', label: 'Morning', hours: '05:00 - 11:59' },
  { id: 'afternoon', label: 'Afternoon', hours: '12:00 - 16:59' },
  { id: 'evening', label: 'Evening', hours: '17:00 - 21:59' },
  { id: 'night', label: 'Night', hours: '22:00 - 04:59' },
];

export const ROADMAP_FEATURES: RoadmapFeature[] = [
  {
    id: 'icon-pack',
    title: 'Icon Pack Support (Icon Pack Studio / ADW / Nova)',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: '14-step pipeline: PackageManager.getResourcesForApplication + XmlPullParser appfilter.xml + PorterDuffXfermode + LruCache + ImageView',
    summary:
      'Discover installed icon packs via ADW/Nova/Icon Pack Studio intents, parse appfilter.xml mappings into a HashMap, composite scale/mask/back/upon layers with Canvas, cache via LruCache, and display in ImageView.',
    targetFiles: ['IconPackEngine.kt', 'Prefs.kt', 'Extra.kt', 'HomeActivity.kt', 'LauncherData.kt'],
    implementationNotes: [
      'Default selection is System Default (off by default).',
      'Parse ComponentInfo{pkg/cls} entries from appfilter.xml via XmlPullParser.',
      'Composite scale, iconback, iconmask (PorterDuffXfermode), and iconupon layers onto Canvas + LruCache.',
    ],
  },
  {
    id: 'icon-overrides-api',
    title: 'Per-App Icon Overrides API for Icon Changer',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'FileProvider / ContentProvider or shared JSON + local PNG directory read by Fluix',
    summary:
      'Expose a clean contract so your separate icon-changer app writes per-package icon overrides (bitmap or pack reference), and Fluix reads them across drawer, search, and suggestions.',
    targetFiles: ['Prefs.kt', 'HomeActivity.kt', 'PinActivity.kt', 'AndroidManifest.xml'],
    implementationNotes: [
      'Store override URIs/paths keyed by packageName in Prefs with an explicit content:// observer or resume reload.',
      'Never expose unauthenticated world-writable storage; validate calling signature or explicit user pick.',
      'Gracefully fall back to default LauncherApps icon if an override file is removed.',
    ],
  },
  {
    id: 'per-element-color',
    title: 'Full Per-Element Color Wheel',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'Compose Canvas HSV color wheel + ARGB Ints persisted in Prefs JSON',
    summary:
      'Extend the single accent hue/saturation control with optional per-element overrides for text, icons, search bar, drawer surface, and highlights.',
    targetFiles: ['Prefs.kt', 'Extra.kt', 'HomeActivity.kt', 'MainActivity.kt'],
    implementationNotes: [
      'Off by default: "Follow monochrome + accent" remains the primary preset.',
      'Export and restore all custom ARGB values inside the existing JSON backup/restore flow.',
      'Ensure minimum contrast warning when user picks low-contrast foreground/background pairs.',
    ],
  },
  {
    id: 'folders',
    title: 'Minimalist Drawer Folders',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'Compose ModalBottomSheet / inline expandable folder rows in LazyColumn',
    summary:
      'Group apps inside the drawer without adding clutter or grids to the home screen. Home screen strictly remains search bar + optional pins.',
    targetFiles: ['Prefs.kt', 'HomeActivity.kt', 'Extra.kt'],
    implementationNotes: [
      'Folders live only in the swipe-up drawer, never on the home screen.',
      'Search still flattens and searches inside folder contents immediately.',
      'Support excluding Private apps from standard folders.',
    ],
  },
  {
    id: 'in-app-apk-installer',
    title: 'In-App APK Installer',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'DownloadManager + FileProvider + REQUEST_INSTALL_PACKAGES (API 26+ canRequestPackageInstalls)',
    summary:
      'Replace the external browser APK download link in Updater.kt with direct progress tracking and system PackageInstaller handoff.',
    targetFiles: ['Updater.kt', 'AndroidManifest.xml', 'res/xml/file_paths.xml'],
    implementationNotes: [
      'Check packageManager.canRequestPackageInstalls() on Android 8.0+ before firing ACTION_INSTALL_PACKAGE.',
      'Verify downloaded APK file exists and matches expected release asset before launching installer.',
      'Keep fallback browser URL option if unknown-app-install permission is declined.',
    ],
  },
  {
    id: 'contacts-files-search',
    title: 'Contacts & Files Search',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'READ_CONTACTS + MediaStore / SAF scoped queries gated behind explicit toggles',
    summary:
      'Opt-in search providers inside the search bar for matching local contacts (call/message quick actions) and recent files alongside apps.',
    targetFiles: ['Prefs.kt', 'Extra.kt', 'HomeActivity.kt', 'AndroidManifest.xml'],
    implementationNotes: [
      'Both Contacts search and Files search are OFF by default; permissions requested only when toggled on.',
      'App matches always appear first so Enter still launches the top matching app predictably.',
      'Zero network calls or contact caching outside active query.',
    ],
  },
  {
    id: 'hidden-apps',
    title: 'Hidden-Apps List (Non-Biometric)',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'StringSet in Prefs + Settings manager modal in Extra.kt',
    summary:
      'Hide bloatware or system utilities from the drawer and search without putting them inside the biometric Private vault.',
    targetFiles: ['Prefs.kt', 'Extra.kt', 'HomeActivity.kt'],
    implementationNotes: [
      'Hidden apps stay hidden from A-Z drawer and suggestions, manageable from Settings.',
      'Distinct from Private apps (which require BiometricPrompt to reveal).',
    ],
  },
  {
    id: 'beta-channel',
    title: 'Beta Update Channel',
    status: 'Spec Ready',
    offByDefault: true,
    androidApiNote: 'Updater.kt tag switch: releases/download/latest vs releases/download/beta',
    summary:
      'Allow opting into pre-release OTA web bundles and beta APK builds via a dedicated "beta" rolling release tag in GitHub Releases.',
    targetFiles: ['Prefs.kt', 'Updater.kt', '.github/workflows/release.yml'],
    implementationNotes: [
      'Defaults to Stable ("latest" tag).',
      'Checks beta tag only when explicitly enabled in Updates settings.',
    ],
  },
];

export function hslToHex(h: number, s: number, l: number = 58): string {
  if (s <= 1) return '#FFFFFF';
  const sNorm = s / 100;
  const lNorm = l / 100;
  const a = sNorm * Math.min(lNorm, 1 - lNorm);
  const f = (n: number) => {
    const k = (n + h / 30) % 12;
    const color = lNorm - a * Math.max(Math.min(k - 3, 9 - k, 1), -1);
    return Math.round(255 * color)
      .toString(16)
      .padStart(2, '0');
  };
  return `#${f(0)}${f(8)}${f(4)}`.toUpperCase();
}
