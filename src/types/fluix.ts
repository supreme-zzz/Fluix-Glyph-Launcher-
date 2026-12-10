export type AnimationStyle = 'fluid' | 'soft' | 'sharp' | 'bounce';
export type IconShape = 'circle' | 'squircle' | 'square';
export type TimeBucket = 'night' | 'morning' | 'afternoon' | 'evening';
export type WallpaperId = 'alpine' | 'concrete' | 'oled';
export type SwipeDownAction = 'notifications' | 'search';
export type DrawerGrouping = 'flat' | 'categories';

export interface HomeFolderChild {
  id: string;
  type: 'app' | 'shortcut';
  packageName: string;
  shortcutId?: string;
  label: string;
  iconKey: string;
  customTint?: string;
}

export interface HomeGridItem {
  id: string;
  type: 'app' | 'shortcut' | 'widget' | 'folder';
  packageName: string;
  shortcutId?: string;
  label: string;
  iconKey: string;
  customTint?: string;
  customIconUrl?: string;
  page: number;
  row: number;
  col: number;
  colSpan: number;
  rowSpan: number;
  isDock?: boolean;
  children?: HomeFolderChild[];
}

export interface PinnedShortcut {
  id: string;
  packageName: string;
  shortcutId: string;
  label: string;
  iconKey: string;
  customTint?: string;
}

export interface FluixPrefs {
  isDefaultLauncher: boolean;
  shortcutPinningEnabled: boolean;
  homeCols: number;
  homeRows: number;
  homePageCount: number;
  defaultHomePage: number;
  dockEnabled: boolean;
  invisibleDock: boolean;
  appSizePercent: number; // 85 to 200
  notificationBadgesEnabled: boolean;
  contactsSearchEnabled: boolean;
  swipeDownAction: SwipeDownAction;
  drawerGrouping: DrawerGrouping;
  animStyle: AnimationStyle;
  animIntensity: number; // 0.3 to 2.0
  lightweightMode: boolean;
  accentHue: number; // 0 to 360
  accentSaturation: number; // 0 to 100 (0 = white)
  drawerAlpha: number; // 0.25 to 0.98
  drawerBlur: number; // 0 to 36 (Android 12+)
  iconShape: IconShape;
  privatePackages: string[];
  hiddenPackages: string[];
  recentPackages: string[];
  selectedIconPack: string;
  stealthScriptSet: boolean;
  stealthPrintSet: boolean;
  homeItems: HomeGridItem[];
  pinnedShortcuts: PinnedShortcut[];
  usageCounts: Record<TimeBucket, Record<string, number>>;
}

export interface AndroidAppItem {
  packageName: string;
  label: string;
  category: string;
  monogram: string;
  accentHex: string;
}

export interface RepoFile {
  path: string;
  language: 'kotlin' | 'xml' | 'html' | 'yaml' | 'markdown' | 'properties' | 'gitignore';
  category: 'root' | 'ci' | 'manifest_res' | 'web' | 'kotlin';
  summary: string;
  content: string;
}

export interface RoadmapFeature {
  id: string;
  title: string;
  status: 'Planned' | 'Spec Ready';
  offByDefault: boolean;
  androidApiNote: string;
  summary: string;
  targetFiles: string[];
  implementationNotes: string[];
}
