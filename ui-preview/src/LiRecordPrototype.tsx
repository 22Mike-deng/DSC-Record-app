import { useCanvasState, useHostTheme } from "./canvas";

type Screen = "home" | "images" | "videos" | "editor" | "detail" | "categories" | "albums" | "settings" | "search" | "empty" | "collection";
type RecordType = "image" | "video";
type ThemeMode = "light" | "dark";
type AccentTone = "violet" | "blue" | "green" | "amber";

type CreationRecord = {
  id: string;
  type: RecordType;
  title: string;
  url: string;
  prompt: string;
  categoryId: string;
  albumId: string;
  created: string;
  updated: string;
};

type Category = { id: string; name: string; tone: AccentTone };
type Album = { id: string; name: string; tone: AccentTone };

type Draft = {
  type: RecordType;
  title: string;
  url: string;
  prompt: string;
  categoryId: string;
  albumId: string;
  editingId: string | null;
};

type DialogState =
  | { kind: "category-form"; mode: "create" | "rename"; id?: string }
  | { kind: "album-form"; mode: "create" | "rename"; id?: string }
  | { kind: "pick-category" }
  | { kind: "pick-album" }
  | { kind: "manage-record"; id: string }
  | { kind: "manage-category"; id: string }
  | { kind: "manage-album"; id: string }
  | { kind: "delete-record"; id: string }
  | { kind: "delete-category"; id: string }
  | { kind: "delete-album"; id: string }
  | { kind: "import" }
  | { kind: "discard" }
  | null;

type PrototypeState = {
  screen: Screen;
  theme: ThemeMode;
  records: CreationRecord[];
  categories: Category[];
  albums: Album[];
  draft: Draft;
  selectedRecordId: string;
  query: string;
  activeType: "all" | RecordType;
  filterCategory: string;
  filterAlbum: string;
  collection: { kind: "category" | "album"; id: string };
  toast: string;
  dialog: DialogState;
  dialogValue: string;
  showErrors: boolean;
};

const emptyDraft: Draft = {
  type: "image",
  title: "",
  url: "",
  prompt: "",
  categoryId: "",
  albumId: "",
  editingId: null,
};

const initialState: PrototypeState = {
  screen: "home",
  theme: "light",
  records: [
    {
      id: "r1",
      type: "image",
      title: "雨夜霓虹 · 角色概念",
      url: "https://example.com/works/rain-neon",
      prompt: "cinematic cyberpunk character, transparent raincoat, neon reflections, wet street, 35mm, dramatic rim light, highly detailed",
      categoryId: "c1",
      albumId: "a1",
      created: "2026-11-28",
      updated: "今天 14:32",
    },
    {
      id: "r2",
      type: "video",
      title: "潮汐之上的旅人",
      url: "https://example.com/works/tide-walker",
      prompt: "slow camera push-in, lone traveler walking on mirror-like water, pastel sunrise, surreal atmosphere, gentle waves, 24fps",
      categoryId: "c2",
      albumId: "a2",
      created: "2026-11-27",
      updated: "今天 11:08",
    },
    {
      id: "r3",
      type: "image",
      title: "苔原上的温室",
      url: "https://example.com/works/tundra-greenhouse",
      prompt: "solitary glass greenhouse in mossy tundra, soft overcast light, miniature ecosystem, architectural photography, quiet mood",
      categoryId: "c2",
      albumId: "a3",
      created: "2026-11-25",
      updated: "昨天 21:16",
    },
    {
      id: "r4",
      type: "image",
      title: "纸质机器人",
      url: "https://example.com/works/paper-robot",
      prompt: "friendly origami robot, folded ivory paper, warm studio background, product visualization, soft shadow, minimal composition",
      categoryId: "c3",
      albumId: "",
      created: "2026-11-24",
      updated: "昨天 16:40",
    },
    {
      id: "r5",
      type: "video",
      title: "齿轮与花",
      url: "https://example.com/works/gears-and-flower",
      prompt: "macro shot of brass gears intertwined with white flowers, mechanical poetry, shallow depth of field, slow orbit camera",
      categoryId: "c3",
      albumId: "a4",
      created: "2026-11-22",
      updated: "11 月 26 日",
    },
  ],
  categories: [
    { id: "c1", name: "角色设计", tone: "violet" },
    { id: "c2", name: "场景概念", tone: "blue" },
    { id: "c3", name: "产品视觉", tone: "green" },
    { id: "c4", name: "灵感碎片", tone: "amber" },
  ],
  albums: [
    { id: "a1", name: "霓虹都市", tone: "violet" },
    { id: "a2", name: "远方漫游", tone: "blue" },
    { id: "a3", name: "微光生态", tone: "green" },
    { id: "a4", name: "机械诗集", tone: "amber" },
  ],
  draft: { ...emptyDraft },
  selectedRecordId: "r1",
  query: "",
  activeType: "all",
  filterCategory: "",
  filterAlbum: "",
  collection: { kind: "category", id: "c1" },
  toast: "",
  dialog: null,
  dialogValue: "",
  showErrors: false,
};

type IconName =
  | "home" | "image" | "video" | "folder" | "album" | "settings" | "search" | "plus"
  | "back" | "chevron" | "link" | "copy" | "edit" | "trash" | "close" | "check"
  | "download" | "upload" | "shield" | "moon" | "sun" | "filter" | "more" | "external"
  | "spark" | "clock" | "grid" | "list" | "alert" | "reset" | "file" | "arrow";

function Icon({ name, size = 20, className = "" }: { name: IconName; size?: number; className?: string }) {
  const paths: Record<IconName, React.ReactNode> = {
    home: <><path d="M3 10.5 12 3l9 7.5" /><path d="M5.5 9.5V21h13V9.5" /><path d="M9.5 21v-7h5v7" /></>,
    image: <><rect x="3" y="4" width="18" height="16" rx="3" /><circle cx="8.5" cy="9.5" r="1.5" /><path d="m4 17 5-5 4 4 3-3 4 4" /></>,
    video: <><rect x="3" y="5" width="13" height="14" rx="3" /><path d="m16 10 5-3v10l-5-3" /></>,
    folder: <path d="M3 7a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z" />,
    album: <><rect x="4" y="3" width="16" height="18" rx="3" /><path d="M8 3v18" /><path d="M12 8h4M12 12h4" /></>,
    settings: <><path d="M4 7h10M18 7h2M4 17h2M10 17h10" /><circle cx="16" cy="7" r="2" /><circle cx="8" cy="17" r="2" /></>,
    search: <><circle cx="10.5" cy="10.5" r="6.5" /><path d="m16 16 4.5 4.5" /></>,
    plus: <path d="M12 5v14M5 12h14" />,
    back: <path d="m14.5 5-7 7 7 7" />,
    chevron: <path d="m9 5 7 7-7 7" />,
    link: <><path d="m10 13 4-4" /><path d="M8.5 15.5 7 17a3.5 3.5 0 0 1-5-5l3-3a3.5 3.5 0 0 1 5 0" /><path d="M15.5 8.5 17 7a3.5 3.5 0 0 1 5 5l-3 3a3.5 3.5 0 0 1-5 0" /></>,
    copy: <><rect x="8" y="8" width="12" height="13" rx="2" /><path d="M16 8V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h3" /></>,
    edit: <><path d="m15 4 5 5" /><path d="M4 20l4.5-1 11-11a2.1 2.1 0 0 0-3-3l-11 11Z" /></>,
    trash: <><path d="M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14" /><path d="M10 11v6M14 11v6" /></>,
    close: <path d="m6 6 12 12M18 6 6 18" />,
    check: <path d="m5 12 4 4L19 6" />,
    download: <><path d="M12 3v12" /><path d="m7 10 5 5 5-5" /><path d="M4 19v2h16v-2" /></>,
    upload: <><path d="M12 16V4" /><path d="m7 9 5-5 5 5" /><path d="M4 19v2h16v-2" /></>,
    shield: <><path d="M12 3 4.5 6v6c0 4.2 3.2 7.4 7.5 9 4.3-1.6 7.5-4.8 7.5-9V6Z" /><path d="m8.5 12 2.5 2.5 4.5-5" /></>,
    moon: <path d="M20 14.5A8.5 8.5 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.5Z" />,
    sun: <><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5 19 19M19 5l-1.5 1.5M6.5 17.5 5 19" /></>,
    filter: <><path d="M4 6h16M7 12h10M10 18h4" /></>,
    more: <><circle cx="5" cy="12" r="1" /><circle cx="12" cy="12" r="1" /><circle cx="19" cy="12" r="1" /></>,
    external: <><path d="M14 4h6v6" /><path d="m20 4-9 9" /><path d="M18 13v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h6" /></>,
    spark: <><path d="m12 3 1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8Z" /><path d="m19 16 .8 2.2L22 19l-2.2.8L19 22l-.8-2.2L16 19l2.2-.8Z" /></>,
    clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
    grid: <><rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" /><rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" /></>,
    list: <><path d="M8 6h13M8 12h13M8 18h13" /><circle cx="3.5" cy="6" r=".7" /><circle cx="3.5" cy="12" r=".7" /><circle cx="3.5" cy="18" r=".7" /></>,
    alert: <><path d="M12 3 2.5 20h19Z" /><path d="M12 9v5M12 17h.01" /></>,
    reset: <><path d="M4 10a8 8 0 1 1 1 7" /><path d="M4 4v6h6" /></>,
    file: <><path d="M6 3h8l4 4v14H6Z" /><path d="M14 3v5h4M9 12h6M9 16h6" /></>,
    arrow: <path d="M4 12h16m-6-6 6 6-6 6" />,
  };
  return <svg className={`lrn-icon ${className}`} width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>;
}

function BrandMark({ size = 42 }: { size?: number }) {
  return (
    <span className="lrn-brand-mark" style={{ width: size, height: size, borderRadius: size * 0.28 }}>
      <span>Li</span>
      <i />
    </span>
  );
}

function Artwork({ seed, type, className = "" }: { seed: number; type: RecordType; className?: string }) {
  const variant = Math.abs(seed) % 5;
  return (
    <svg className={`lrn-artwork ${className}`} viewBox="0 0 320 220" role="img" aria-label={type === "image" ? "示例图片封面插画" : "示例视频封面插画"}>
      {variant === 0 && <>
        <rect width="320" height="220" fill="#151C39" />
        <circle cx="242" cy="50" r="27" fill="#B7A7FF" opacity=".9" />
        <rect x="18" y="62" width="72" height="158" fill="#202A50" />
        <rect x="100" y="32" width="82" height="188" fill="#26325B" />
        <rect x="194" y="84" width="108" height="136" fill="#1D274B" />
        <path d="M44 82v118M120 54v146M220 106v114" stroke="#5D6BA5" strokeWidth="3" opacity=".65" />
        <path d="M30 106h50M112 79h58M208 132h78" stroke="#EF6FB2" strokeWidth="4" />
        <path d="M30 126h50M112 104h58M208 154h78" stroke="#67D5EF" strokeWidth="3" />
        <path d="M0 191 320 177v43H0Z" fill="#10162F" />
        <path d="m144 220 22-55h18l19 55" fill="#0B1026" />
        <circle cx="174" cy="145" r="12" fill="#0B1026" />
        <path d="M54 205h92M210 199h61" stroke="#796DFF" strokeWidth="3" opacity=".8" />
      </>}
      {variant === 1 && <>
        <rect width="320" height="220" fill="#F2D8C8" />
        <circle cx="226" cy="64" r="35" fill="#FFF2D9" />
        <path d="M0 120c54-28 100 24 155 0s105-16 165 7v93H0Z" fill="#7FB7C7" />
        <path d="M0 148c58-24 104 20 160-2s101-10 160 8v66H0Z" fill="#4D8FA9" />
        <path d="M0 177c70-20 110 16 170-4s100-4 150 8v39H0Z" fill="#2E6888" />
        <path d="M124 220c10-33 27-48 30-70h13c4 25 18 40 26 70" fill="#243E55" />
        <circle cx="164" cy="135" r="9" fill="#243E55" />
        <path d="M34 154h54M231 174h57M75 194h70" stroke="#D7F0F1" strokeWidth="3" opacity=".65" />
      </>}
      {variant === 2 && <>
        <rect width="320" height="220" fill="#C7D4C2" />
        <path d="M0 185c70-24 128-8 190-18 58-9 90-4 130 9v44H0Z" fill="#7D9B77" />
        <path d="M78 185V91l82-53 82 53v94" fill="#DCE9DF" fillOpacity=".82" stroke="#F2F7F2" strokeWidth="5" />
        <path d="M160 38v147M78 94h164M111 185V76M209 185V76" stroke="#F2F7F2" strokeWidth="4" />
        <path d="M54 220c5-47 26-66 42-93M268 220c-6-43-26-70-43-95" stroke="#456C4E" strokeWidth="5" />
        <path d="M73 168c-24-3-33-18-31-36 23 2 34 15 31 36ZM89 145c-5-24 5-38 22-43 7 21-2 36-22 43ZM251 164c24-5 32-21 29-38-22 4-32 18-29 38ZM234 141c4-24-7-37-24-41-6 21 4 35 24 41Z" fill="#527B58" />
        <path d="M0 207c68-14 120 3 179-5 73-10 101-3 141 6v12H0Z" fill="#668762" />
      </>}
      {variant === 3 && <>
        <rect width="320" height="220" fill="#EFE7DA" />
        <ellipse cx="164" cy="192" rx="80" ry="13" fill="#D9CCBA" />
        <path d="M116 65h88a12 12 0 0 1 12 12v63a12 12 0 0 1-12 12h-88a12 12 0 0 1-12-12V77a12 12 0 0 1 12-12Z" fill="#FAF6EF" stroke="#C9BBA8" strokeWidth="3" />
        <path d="M160 38v27" stroke="#9D8E7B" strokeWidth="4" />
        <circle cx="160" cy="33" r="7" fill="#B5A48E" />
        <circle cx="139" cy="99" r="9" fill="#394257" />
        <circle cx="182" cy="99" r="9" fill="#394257" />
        <circle cx="141" cy="96" r="3" fill="#F7F2E9" />
        <circle cx="184" cy="96" r="3" fill="#F7F2E9" />
        <path d="M147 126h26" stroke="#9D8E7B" strokeWidth="4" strokeLinecap="round" />
        <rect x="108" y="149" width="104" height="43" rx="12" fill="#F8F3EA" stroke="#C9BBA8" strokeWidth="3" />
        <path d="M90 158l-18 8v25l18 8M230 158l18 8v25l-18 8" fill="#E1D5C4" stroke="#C9BBA8" strokeWidth="3" />
        <path d="M132 178h56" stroke="#B5A48E" strokeWidth="4" strokeDasharray="5 6" />
      </>}
      {variant === 4 && <>
        <rect width="320" height="220" fill="#332B2A" />
        <circle cx="105" cy="101" r="51" fill="none" stroke="#C99B5B" strokeWidth="17" strokeDasharray="9 8" />
        <circle cx="105" cy="101" r="22" fill="#E3BE7C" />
        <circle cx="218" cy="137" r="36" fill="none" stroke="#A97D49" strokeWidth="13" strokeDasharray="8 7" />
        <circle cx="218" cy="137" r="14" fill="#D6AA68" />
        <path d="M169 220c-7-57 8-88 27-116" stroke="#78906F" strokeWidth="5" />
        <path d="M181 158c-30-6-39-23-35-43 28 5 39 21 35 43ZM190 137c5-27 21-39 42-35-4 26-19 38-42 35Z" fill="#8FA383" />
        <g fill="#F5E7D1">
          <ellipse cx="198" cy="91" rx="10" ry="21" transform="rotate(-28 198 91)" />
          <ellipse cx="198" cy="91" rx="10" ry="21" transform="rotate(28 198 91)" />
          <ellipse cx="198" cy="91" rx="10" ry="21" transform="rotate(90 198 91)" />
        </g>
        <circle cx="198" cy="91" r="8" fill="#C99B5B" />
      </>}
      {type === "video" && <g><rect x="130" y="82" width="60" height="56" rx="18" fill="#111827" fillOpacity=".62" /><path d="m149 97 25 13-25 13Z" fill="#FFFFFF" /></g>}
    </svg>
  );
}

function StatusBar() {
  return (
    <div className="lrn-statusbar">
      <span>9:41</span>
      <div className="lrn-status-icons"><span className="lrn-signal"><i /><i /><i /><i /></span><span className="lrn-wifi" /><span className="lrn-battery" /></div>
    </div>
  );
}

function AppBar({ title, onBack, right, subtitle }: { title: string; onBack?: () => void; right?: React.ReactNode; subtitle?: string }) {
  return (
    <header className="lrn-appbar">
      <div className="lrn-appbar-left">
        {onBack && <button className="lrn-icon-button" onClick={onBack} aria-label="返回"><Icon name="back" /></button>}
        <div><h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>
      </div>
      {right}
    </header>
  );
}

function EmptyState({ type, onAdd }: { type: RecordType; onAdd: () => void }) {
  return (
    <div className="lrn-empty-state">
      <div className="lrn-empty-art"><span className="lrn-empty-card back" /><span className="lrn-empty-card front"><Icon name={type === "image" ? "image" : "video"} size={34} /></span><span className="lrn-empty-spark"><Icon name="spark" size={17} /></span></div>
      <h2>还没有{type === "image" ? "图片" : "视频"}记录</h2>
      <p>把作品链接和提示词放在一起，<br />下次灵感来临时，一切都有迹可循。</p>
      <button className="lrn-button primary" onClick={onAdd}><Icon name="plus" size={18} />新增第一条记录</button>
    </div>
  );
}

function TypeBadge({ type }: { type: RecordType }) {
  return <span className={`lrn-type-badge ${type}`}><Icon name={type === "image" ? "image" : "video"} size={12} />{type === "image" ? "图片" : "视频"}</span>;
}

function RecordCard({ record, category, onClick }: { record: CreationRecord; category?: Category; onClick: () => void }) {
  const seed = Number(record.id.replace(/\D/g, "")) || record.title.length;
  return (
    <button className="lrn-record-card" onClick={onClick}>
      <div className="lrn-record-cover"><Artwork seed={seed} type={record.type} /><TypeBadge type={record.type} /></div>
      <div className="lrn-record-card-body">
        <h3>{record.title}</h3>
        <div className="lrn-record-meta"><span className={`lrn-dot ${category?.tone || "violet"}`} />{category?.name || "未分类"}<span className="lrn-meta-divider">·</span>{record.updated}</div>
      </div>
    </button>
  );
}

function VideoRow({ record, category, album, onClick }: { record: CreationRecord; category?: Category; album?: Album; onClick: () => void }) {
  const seed = Number(record.id.replace(/\D/g, "")) || record.title.length;
  return (
    <button className="lrn-video-row" onClick={onClick}>
      <div className="lrn-video-cover"><Artwork seed={seed} type="video" /><span className="lrn-play-mini"><Icon name="video" size={14} /></span></div>
      <div className="lrn-video-info">
        <h3>{record.title}</h3>
        <p>{category?.name || "未分类"}{album ? ` · ${album.name}` : " · 未加入专辑"}</p>
        <span>{record.updated}</span>
      </div>
      <Icon name="chevron" size={17} className="lrn-row-chevron" />
    </button>
  );
}

function BottomNav({ active, onNavigate }: { active: Screen; onNavigate: (screen: Screen) => void }) {
  const items: { screen: Screen; label: string; icon: IconName }[] = [
    { screen: "home", label: "首页", icon: "home" },
    { screen: "images", label: "图片", icon: "image" },
    { screen: "videos", label: "视频", icon: "video" },
    { screen: "categories", label: "分类", icon: "folder" },
    { screen: "albums", label: "专辑", icon: "album" },
  ];
  return (
    <nav className="lrn-bottom-nav" aria-label="主导航">
      {items.map(item => <button key={item.screen} className={active === item.screen ? "active" : ""} onClick={() => onNavigate(item.screen)}><Icon name={item.icon} size={21} /><span>{item.label}</span></button>)}
    </nav>
  );
}

function FilterChips({ state, update }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void }) {
  const category = state.categories.find(item => item.id === state.filterCategory);
  const album = state.albums.find(item => item.id === state.filterAlbum);
  return (
    <div className="lrn-filter-row">
      <button className={`lrn-filter-chip ${state.filterCategory ? "selected" : ""}`} onClick={() => update({ dialog: { kind: "pick-category" } })}>{category?.name || "全部分类"}<Icon name="chevron" size={12} /></button>
      <button className={`lrn-filter-chip ${state.filterAlbum ? "selected" : ""}`} onClick={() => update({ dialog: { kind: "pick-album" } })}>{album?.name || "全部专辑"}<Icon name="chevron" size={12} /></button>
      {(state.filterCategory || state.filterAlbum) && <button className="lrn-filter-clear" onClick={() => update({ filterCategory: "", filterAlbum: "" })}>清除</button>}
    </div>
  );
}

function HomeScreen({ state, update, navigate, openEditor, openRecord }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; navigate: (screen: Screen) => void; openEditor: (type: RecordType, record?: CreationRecord) => void; openRecord: (id: string) => void }) {
  const images = state.records.filter(record => record.type === "image").length;
  const videos = state.records.length - images;
  const visible = state.records.filter(record => state.activeType === "all" || record.type === state.activeType).slice(0, 4);
  return (
    <div className="lrn-screen-scroll">
      <header className="lrn-home-header">
        <div className="lrn-brand-lockup"><BrandMark /><div><h1>LiRecord Note</h1><p>让每一次灵感，都有迹可循</p></div></div>
        <button className="lrn-icon-button" onClick={() => navigate("settings")} aria-label="设置"><Icon name="settings" /></button>
      </header>
      <div className="lrn-page-content">
        <button className="lrn-searchbox" onClick={() => navigate("search")}><Icon name="search" size={18} /><span>搜索标题、链接或提示词</span></button>
        <section className="lrn-library-card">
          <div className="lrn-library-orbit one" /><div className="lrn-library-orbit two" />
          <div className="lrn-library-top"><div><span className="lrn-eyebrow">MY CREATION LIBRARY</span><h2>我的创作库</h2></div><span className="lrn-local-pill"><Icon name="shield" size={12} />本地存储</span></div>
          <div className="lrn-library-stats"><div><strong>{state.records.length}</strong><span>全部记录</span></div><div><strong>{images}</strong><span>图片</span></div><div><strong>{videos}</strong><span>视频</span></div></div>
          <div className="lrn-quick-actions"><button onClick={() => openEditor("image")}><Icon name="image" size={17} />记录图片</button><button onClick={() => openEditor("video")}><Icon name="video" size={17} />记录视频</button></div>
        </section>
        <div className="lrn-section-heading"><h2>最近记录</h2><button onClick={() => navigate("images")}>查看全部<Icon name="chevron" size={13} /></button></div>
        <div className="lrn-segmented"><button className={state.activeType === "all" ? "active" : ""} onClick={() => update({ activeType: "all" })}>全部</button><button className={state.activeType === "image" ? "active" : ""} onClick={() => update({ activeType: "image" })}>图片</button><button className={state.activeType === "video" ? "active" : ""} onClick={() => update({ activeType: "video" })}>视频</button></div>
        {visible.length ? <div className="lrn-record-grid">{visible.map(record => <RecordCard key={record.id} record={record} category={state.categories.find(item => item.id === record.categoryId)} onClick={() => openRecord(record.id)} />)}</div> : <EmptyState type={state.activeType === "video" ? "video" : "image"} onAdd={() => openEditor(state.activeType === "video" ? "video" : "image")} />}
        <p className="lrn-local-note"><Icon name="shield" size={13} />数据仅保存在此设备，不会上传</p>
      </div>
    </div>
  );
}

function RecordListScreen({ type, state, update, openEditor, openRecord }: { type: RecordType; state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; openEditor: (recordType: RecordType, record?: CreationRecord) => void; openRecord: (id: string) => void }) {
  const records = state.records.filter(record => record.type === type && (!state.filterCategory || record.categoryId === state.filterCategory) && (!state.filterAlbum || record.albumId === state.filterAlbum));
  return (
    <div className="lrn-screen-scroll">
      <AppBar title={type === "image" ? "图片记录" : "视频记录"} subtitle={`共 ${records.length} 条${type === "image" ? "图片" : "视频"}灵感`} right={<button className="lrn-icon-button filled" onClick={() => openEditor(type)} aria-label="新增记录"><Icon name="plus" /></button>} />
      <div className="lrn-page-content list-content">
        <button className="lrn-searchbox" onClick={() => update({ screen: "search", query: "" })}><Icon name="search" size={18} /><span>搜索{type === "image" ? "图片" : "视频"}记录</span></button>
        <FilterChips state={state} update={update} />
        {records.length ? (type === "image" ? <div className="lrn-record-grid">{records.map(record => <RecordCard key={record.id} record={record} category={state.categories.find(item => item.id === record.categoryId)} onClick={() => openRecord(record.id)} />)}</div> : <div className="lrn-video-list">{records.map(record => <VideoRow key={record.id} record={record} category={state.categories.find(item => item.id === record.categoryId)} album={state.albums.find(item => item.id === record.albumId)} onClick={() => openRecord(record.id)} />)}</div>) : <EmptyState type={type} onAdd={() => openEditor(type)} />}
      </div>
      <button className="lrn-fab" onClick={() => openEditor(type)} aria-label="新增记录"><Icon name="plus" size={25} /></button>
    </div>
  );
}

function EditorScreen({ state, update, onBack, onSave }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; onBack: () => void; onSave: () => void }) {
  const draft = state.draft;
  const setDraft = (patch: Partial<Draft>) => update({ draft: { ...draft, ...patch } });
  const category = state.categories.find(item => item.id === draft.categoryId);
  const album = state.albums.find(item => item.id === draft.albumId);
  const titleError = state.showErrors && !draft.title.trim();
  const urlError = state.showErrors && !/^https?:\/\/.+\..+/i.test(draft.url.trim());
  const promptError = state.showErrors && !draft.prompt.trim();
  const categoryError = state.showErrors && !draft.categoryId;
  return (
    <div className="lrn-editor-screen">
      <AppBar title={draft.editingId ? "编辑记录" : "新增记录"} onBack={onBack} right={<button className="lrn-text-button" onClick={onSave}>保存</button>} />
      <div className="lrn-screen-scroll editor-scroll">
        <div className="lrn-page-content">
          <div className="lrn-type-switch"><button className={draft.type === "image" ? "active" : ""} disabled={!!draft.editingId} onClick={() => setDraft({ type: "image" })}><Icon name="image" size={18} />图片记录</button><button className={draft.type === "video" ? "active" : ""} disabled={!!draft.editingId} onClick={() => setDraft({ type: "video" })}><Icon name="video" size={18} />视频记录</button></div>
          <div className="lrn-form-field"><label htmlFor="title">标题 <em>*</em></label><input id="title" className={titleError ? "invalid" : ""} value={draft.title} maxLength={120} onChange={event => setDraft({ title: event.target.value })} placeholder="给这次创作起个名字" />{titleError && <span className="lrn-field-error">请输入标题</span>}</div>
          <div className="lrn-form-field"><label htmlFor="url">{draft.type === "image" ? "图片" : "作品"}链接 <em>*</em></label><div className={`lrn-input-with-icon ${urlError ? "invalid" : ""}`}><Icon name="link" size={18} /><input id="url" value={draft.url} maxLength={2048} onChange={event => setDraft({ url: event.target.value })} placeholder="https://..." /></div><span className={urlError ? "lrn-field-error" : "lrn-field-help"}>{urlError ? "请输入有效的 HTTP 或 HTTPS 链接" : "仅保存链接，不会上传或下载作品文件"}</span></div>
          <div className="lrn-form-field"><div className="lrn-label-row"><label htmlFor="prompt">生成提示词 <em>*</em></label><span>{draft.prompt.length} / 20000</span></div><textarea id="prompt" className={promptError ? "invalid" : ""} value={draft.prompt} maxLength={20000} onChange={event => setDraft({ prompt: event.target.value })} placeholder="粘贴完整提示词，保留换行和参数..." rows={6} />{promptError && <span className="lrn-field-error">请输入生成提示词</span>}</div>
          <div className="lrn-form-field"><label>分类 <em>*</em></label><button className={`lrn-select-field ${categoryError ? "invalid" : ""}`} onClick={() => update({ dialog: { kind: "pick-category" } })}><span className={category ? `lrn-select-icon ${category.tone}` : "lrn-select-icon empty"}><Icon name="folder" size={17} /></span><span className={category ? "" : "placeholder"}>{category?.name || "选择分类"}</span><Icon name="chevron" size={16} /></button>{categoryError && <span className="lrn-field-error">请选择分类</span>}</div>
          <div className="lrn-form-field"><div className="lrn-label-row"><label>专辑</label><span>可选</span></div><button className="lrn-select-field" onClick={() => update({ dialog: { kind: "pick-album" } })}><span className={`lrn-select-icon ${album?.tone || "empty"}`}><Icon name="album" size={17} /></span><span className={album ? "" : "placeholder"}>{album?.name || "未加入专辑"}</span><Icon name="chevron" size={16} /></button></div>
          <div className="lrn-editor-tip"><Icon name="spark" size={17} /><p>链接可能随时间失效，建议同时保留完整提示词。</p></div>
        </div>
      </div>
      <div className="lrn-editor-footer"><button className="lrn-button primary large" onClick={onSave}><Icon name="check" size={18} />{draft.editingId ? "保存修改" : "保存记录"}</button></div>
    </div>
  );
}

function DetailScreen({ state, update, onBack, onEdit, onOpenLink }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; onBack: () => void; onEdit: () => void; onOpenLink: () => void }) {
  const record = state.records.find(item => item.id === state.selectedRecordId) || state.records[0];
  if (!record) return <EmptyState type="image" onAdd={onEdit} />;
  const category = state.categories.find(item => item.id === record.categoryId);
  const album = state.albums.find(item => item.id === record.albumId);
  const seed = Number(record.id.replace(/\D/g, "")) || record.title.length;
  return (
    <div className="lrn-detail-screen">
      <div className="lrn-screen-scroll">
        <div className="lrn-detail-cover"><Artwork seed={seed} type={record.type} /><div className="lrn-detail-cover-actions"><button className="lrn-icon-button glass" onClick={onBack} aria-label="返回"><Icon name="back" /></button><button className="lrn-icon-button glass" onClick={() => update({ dialog: { kind: "manage-record", id: record.id } })} aria-label="更多操作"><Icon name="more" /></button></div><TypeBadge type={record.type} /></div>
        <div className="lrn-page-content detail-content">
          <h1>{record.title}</h1>
          <p className="lrn-detail-time">更新于 {record.updated}</p>
          <div className="lrn-detail-tags"><button onClick={() => update({ collection: { kind: "category", id: record.categoryId }, screen: "collection" })}><Icon name="folder" size={14} />{category?.name || "未分类"}</button><button onClick={() => album && update({ collection: { kind: "album", id: album.id }, screen: "collection" })}><Icon name="album" size={14} />{album?.name || "未加入专辑"}</button></div>
          <section className="lrn-detail-section"><div className="lrn-detail-section-title"><h2>作品链接</h2><button onClick={onOpenLink}><Icon name="external" size={14} />打开</button></div><button className="lrn-link-card" onClick={onOpenLink}><span className="lrn-link-icon"><Icon name="link" size={18} /></span><span><strong>{record.url.replace(/^https?:\/\//, "")}</strong><small>{record.type === "image" ? "图片作品链接" : "视频作品链接"}</small></span><Icon name="chevron" size={16} /></button></section>
          <section className="lrn-detail-section"><div className="lrn-detail-section-title"><h2>生成提示词</h2><button onClick={() => update({ toast: "提示词已复制到剪贴板" })}><Icon name="copy" size={14} />复制</button></div><div className="lrn-prompt-card">{record.prompt}</div></section>
          <div className="lrn-detail-info"><span>创建于 {record.created}</span><span>记录 ID · {record.id.toUpperCase()}</span></div>
        </div>
      </div>
      <div className="lrn-detail-footer"><button className="lrn-button secondary" onClick={onEdit}><Icon name="edit" size={17} />编辑</button><button className="lrn-button primary" onClick={onOpenLink}><Icon name="external" size={17} />打开原链接</button></div>
    </div>
  );
}

function CategoryScreen({ state, update }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void }) {
  return (
    <div className="lrn-screen-scroll">
      <AppBar title="分类" subtitle="让作品各归其位" right={<button className="lrn-icon-button filled" onClick={() => update({ dialog: { kind: "category-form", mode: "create" }, dialogValue: "" })} aria-label="新建分类"><Icon name="plus" /></button>} />
      <div className="lrn-page-content">
        <div className="lrn-summary-strip"><span className="lrn-summary-icon"><Icon name="folder" size={21} /></span><div><strong>{state.categories.length} 个分类</strong><p>图片与视频共用分类，统一整理</p></div></div>
        <div className="lrn-section-heading compact"><h2>全部分类</h2><span>记录数</span></div>
        <div className="lrn-management-list">{state.categories.map(category => {
          const count = state.records.filter(record => record.categoryId === category.id).length;
          return <div className="lrn-management-row" key={category.id}><button className="lrn-management-main" onClick={() => update({ collection: { kind: "category", id: category.id }, screen: "collection" })}><span className={`lrn-category-icon ${category.tone}`}><Icon name="folder" size={20} /></span><span className="lrn-management-name"><strong>{category.name}</strong><small>图片与视频</small></span><span className="lrn-count-badge">{count}</span><Icon name="chevron" size={16} /></button><button className="lrn-more-button" onClick={() => update({ dialog: { kind: "manage-category", id: category.id } })} aria-label={`管理${category.name}`}><Icon name="more" size={17} /></button></div>;
        })}</div>
        <button className="lrn-add-row" onClick={() => update({ dialog: { kind: "category-form", mode: "create" }, dialogValue: "" })}><Icon name="plus" size={18} />新建分类</button>
        <div className="lrn-inline-note"><Icon name="alert" size={15} /><span>删除分类前，需要先移动该分类下的记录。</span></div>
      </div>
    </div>
  );
}

function AlbumScreen({ state, update }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void }) {
  return (
    <div className="lrn-screen-scroll">
      <AppBar title="专辑" subtitle="把同主题灵感收在一起" right={<button className="lrn-icon-button filled" onClick={() => update({ dialog: { kind: "album-form", mode: "create" }, dialogValue: "" })} aria-label="新建专辑"><Icon name="plus" /></button>} />
      <div className="lrn-page-content">
        <div className="lrn-summary-strip"><span className="lrn-summary-icon album"><Icon name="album" size={21} /></span><div><strong>{state.albums.length} 张专辑</strong><p>一条记录最多加入一张专辑</p></div></div>
        <div className="lrn-section-heading compact"><h2>全部专辑</h2><span>记录数</span></div>
        <div className="lrn-management-list">{state.albums.map(album => {
          const count = state.records.filter(record => record.albumId === album.id).length;
          return <div className="lrn-management-row" key={album.id}><button className="lrn-management-main" onClick={() => update({ collection: { kind: "album", id: album.id }, screen: "collection" })}><span className={`lrn-category-icon ${album.tone}`}><Icon name="album" size={20} /></span><span className="lrn-management-name"><strong>{album.name}</strong><small>{count ? `${count} 条创作记录` : "还没有记录"}</small></span><span className="lrn-count-badge">{count}</span><Icon name="chevron" size={16} /></button><button className="lrn-more-button" onClick={() => update({ dialog: { kind: "manage-album", id: album.id } })} aria-label={`管理${album.name}`}><Icon name="more" size={17} /></button></div>;
        })}</div>
        <button className="lrn-add-row" onClick={() => update({ dialog: { kind: "album-form", mode: "create" }, dialogValue: "" })}><Icon name="plus" size={18} />新建专辑</button>
        <div className="lrn-inline-note"><Icon name="shield" size={15} /><span>删除专辑不会删除记录，记录会移至“未加入专辑”。</span></div>
      </div>
    </div>
  );
}

function CollectionScreen({ state, update, openRecord, openEditor }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; openRecord: (id: string) => void; openEditor: (type: RecordType) => void }) {
  const isCategory = state.collection.kind === "category";
  const item = (isCategory ? state.categories : state.albums).find(entry => entry.id === state.collection.id);
  const records = state.records.filter(record => isCategory ? record.categoryId === state.collection.id : record.albumId === state.collection.id);
  return (
    <div className="lrn-screen-scroll">
      <AppBar title={item?.name || (isCategory ? "分类" : "专辑")} subtitle={`${records.length} 条创作记录`} onBack={() => update({ screen: isCategory ? "categories" : "albums" })} right={<button className="lrn-icon-button" onClick={() => update({ dialog: isCategory ? { kind: "manage-category", id: state.collection.id } : { kind: "manage-album", id: state.collection.id } })} aria-label="管理"><Icon name="more" /></button>} />
      <div className="lrn-page-content">
        <div className={`lrn-collection-hero ${item?.tone || "violet"}`}><span><Icon name={isCategory ? "folder" : "album"} size={26} /></span><div><small>{isCategory ? "分类" : "专辑"}</small><h2>{item?.name}</h2><p>{records.filter(record => record.type === "image").length} 张图片 · {records.filter(record => record.type === "video").length} 段视频</p></div></div>
        {records.length ? <div className="lrn-video-list collection-list">{records.map(record => <VideoRow key={record.id} record={record} category={state.categories.find(categoryItem => categoryItem.id === record.categoryId)} album={state.albums.find(albumItem => albumItem.id === record.albumId)} onClick={() => openRecord(record.id)} />)}</div> : <div className="lrn-empty-state small"><div className="lrn-empty-art"><span className="lrn-empty-card front"><Icon name={isCategory ? "folder" : "album"} size={32} /></span></div><h2>这里还没有记录</h2><p>新增一条作品，把它放进这个{isCategory ? "分类" : "专辑"}。</p><button className="lrn-button primary" onClick={() => openEditor("image")}><Icon name="plus" size={17} />新增记录</button></div>}
      </div>
    </div>
  );
}

function SearchScreen({ state, update, openRecord }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; openRecord: (id: string) => void }) {
  const keyword = state.query.trim().toLowerCase();
  const records = keyword ? state.records.filter(record => `${record.title} ${record.url} ${record.prompt}`.toLowerCase().includes(keyword)) : [];
  return (
    <div className="lrn-screen-scroll">
      <AppBar title="搜索记录" onBack={() => update({ screen: "home" })} />
      <div className="lrn-page-content">
        <div className="lrn-searchbox active"><Icon name="search" size={18} /><input value={state.query} onChange={event => update({ query: event.target.value })} placeholder="搜索标题、链接或提示词" autoFocus />{state.query && <button onClick={() => update({ query: "" })} aria-label="清除搜索"><Icon name="close" size={16} /></button>}</div>
        {!keyword ? <><div className="lrn-section-heading compact"><h2>试试搜索</h2></div><div className="lrn-keyword-list">{["角色", "霓虹", "greenhouse", "cinematic"].map(word => <button key={word} onClick={() => update({ query: word })}><Icon name="search" size={14} />{word}</button>)}</div><div className="lrn-search-tip"><Icon name="spark" size={23} /><h3>灵感不该被忘记</h3><p>输入提示词中的片段，也能找回当时的创作。</p></div></> : records.length ? <><p className="lrn-result-count">找到 {records.length} 条相关记录</p><div className="lrn-video-list">{records.map(record => <VideoRow key={record.id} record={record} category={state.categories.find(item => item.id === record.categoryId)} album={state.albums.find(item => item.id === record.albumId)} onClick={() => openRecord(record.id)} />)}</div></> : <div className="lrn-empty-state small"><div className="lrn-empty-art"><span className="lrn-empty-card front"><Icon name="search" size={32} /></span></div><h2>没有找到相关记录</h2><p>换一个关键词，或检查筛选条件。</p><button className="lrn-button secondary" onClick={() => update({ query: "" })}>清除搜索</button></div>}
      </div>
    </div>
  );
}

function SettingsScreen({ state, update }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void }) {
  return (
    <div className="lrn-screen-scroll">
      <AppBar title="设置" subtitle="本地优先，简单安心" onBack={() => update({ screen: "home" })} />
      <div className="lrn-page-content">
        <div className="lrn-settings-brand"><BrandMark size={58} /><h2>LiRecord Note</h2><p>版本 1.0.0 · 原型预览</p></div>
        <section className="lrn-privacy-card"><span className="lrn-privacy-icon"><Icon name="shield" size={24} /></span><div><h3>你的创作，只属于你</h3><p>记录保存在此设备，不上传服务器，不需要注册账号。</p></div><span className="lrn-status-dot" /></section>
        <div className="lrn-settings-group"><h2>数据与备份</h2><button onClick={() => update({ toast: "原型演示：已生成本地 JSON 备份" })}><span className="lrn-setting-icon"><Icon name="download" size={19} /></span><span><strong>导出备份</strong><small>保存全部记录、分类和专辑</small></span><Icon name="chevron" size={16} /></button><button onClick={() => update({ dialog: { kind: "import" } })}><span className="lrn-setting-icon"><Icon name="upload" size={19} /></span><span><strong>导入备份</strong><small>从本地 JSON 文件恢复</small></span><Icon name="chevron" size={16} /></button></div>
        <div className="lrn-settings-group"><h2>外观</h2><button onClick={() => update({ theme: state.theme === "light" ? "dark" : "light" })}><span className="lrn-setting-icon"><Icon name={state.theme === "light" ? "moon" : "sun"} size={19} /></span><span><strong>深色模式</strong><small>{state.theme === "light" ? "当前跟随原型浅色主题" : "当前使用深色主题"}</small></span><span className={`lrn-switch ${state.theme === "dark" ? "on" : ""}`}><i /></span></button></div>
        <div className="lrn-settings-group"><h2>关于</h2><button onClick={() => update({ toast: "LiRecord Note · 让灵感有迹可循" })}><span className="lrn-setting-icon"><Icon name="file" size={19} /></span><span><strong>隐私说明</strong><small>仅访问你主动填写的作品链接</small></span><Icon name="chevron" size={16} /></button><button onClick={() => update({ toast: "当前为 UI 原型，尚未接入安卓数据库" })}><span className="lrn-setting-icon"><Icon name="spark" size={19} /></span><span><strong>关于 LiRecord Note</strong><small>轻量级 AIGC 创作记录工具</small></span><Icon name="chevron" size={16} /></button></div>
        <p className="lrn-settings-footer">LiRecord Note<br />记录灵感，留住创作。</p>
      </div>
    </div>
  );
}

function DialogLayer({ state, update, confirmDialog }: { state: PrototypeState; update: (patch: Partial<PrototypeState>) => void; confirmDialog: () => void }) {
  const dialog = state.dialog;
  if (!dialog) return null;
  const close = () => update({ dialog: null, dialogValue: "" });
  let title = "";
  let content: React.ReactNode = null;
  let confirmLabel = "确认";
  if (dialog.kind === "category-form" || dialog.kind === "album-form") {
    const isCategory = dialog.kind === "category-form";
    title = `${dialog.mode === "create" ? "新建" : "重命名"}${isCategory ? "分类" : "专辑"}`;
    content = <><div className="lrn-dialog-field"><label>{isCategory ? "分类名称" : "专辑名称"}</label><input value={state.dialogValue} maxLength={isCategory ? 40 : 60} onChange={event => update({ dialogValue: event.target.value })} placeholder={isCategory ? "例如：角色设计" : "例如：霓虹都市"} autoFocus /></div><p className="lrn-dialog-help">{isCategory ? "分类用于组织图片和视频记录。" : "专辑用于把同主题作品放在一起。"}</p></>;
    confirmLabel = "保存";
  } else if (dialog.kind === "pick-category" || dialog.kind === "pick-album") {
    const isCategory = dialog.kind === "pick-category";
    const items = isCategory ? state.categories : state.albums;
    const selected = isCategory ? state.draft.categoryId : state.draft.albumId;
    title = isCategory ? "选择分类" : "选择专辑";
    content = <div className="lrn-picker-list">{!isCategory && <button onClick={() => { update({ draft: { ...state.draft, albumId: "" }, dialog: null }); }}><span className="lrn-select-icon empty"><Icon name="close" size={16} /></span><span>未加入专辑</span>{!selected && <Icon name="check" size={18} />}</button>}{items.map(item => <button key={item.id} onClick={() => { update({ draft: isCategory ? { ...state.draft, categoryId: item.id } : { ...state.draft, albumId: item.id }, dialog: null }); }}><span className={`lrn-select-icon ${item.tone}`}><Icon name={isCategory ? "folder" : "album"} size={16} /></span><span>{item.name}</span>{selected === item.id && <Icon name="check" size={18} />}</button>)}</div>;
    confirmLabel = "";
  } else if (dialog.kind === "manage-record" || dialog.kind === "manage-category" || dialog.kind === "manage-album") {
    const isRecord = dialog.kind === "manage-record";
    const id = dialog.id;
    title = isRecord ? "记录操作" : dialog.kind === "manage-category" ? "分类操作" : "专辑操作";
    content = <div className="lrn-action-list"><button onClick={() => { const record = state.records.find(item => item.id === id); update({ dialog: null, screen: "editor", showErrors: false, draft: record ? { type: record.type, title: record.title, url: record.url, prompt: record.prompt, categoryId: record.categoryId, albumId: record.albumId, editingId: record.id } : state.draft }); }}><Icon name="edit" size={18} />编辑</button>{!isRecord && <button onClick={() => { const isCategory = dialog.kind === "manage-category"; const item = (isCategory ? state.categories : state.albums).find(entry => entry.id === id); update({ dialog: isCategory ? { kind: "category-form", mode: "rename", id } : { kind: "album-form", mode: "rename", id }, dialogValue: item?.name || "" }); }}><Icon name="edit" size={18} />重命名</button>}<button className="danger" onClick={() => update({ dialog: isRecord ? { kind: "delete-record", id } : dialog.kind === "manage-category" ? { kind: "delete-category", id } : { kind: "delete-album", id } })}><Icon name="trash" size={18} />删除</button></div>;
    confirmLabel = "";
  } else if (dialog.kind === "delete-record") {
    title = "删除这条记录？";
    content = <p className="lrn-dialog-copy">记录删除后无法恢复，分类和专辑不会受到影响。</p>;
    confirmLabel = "确认删除";
  } else if (dialog.kind === "delete-category") {
    const count = state.records.filter(record => record.categoryId === dialog.id).length;
    title = count ? "暂时无法删除分类" : "删除这个分类？";
    content = <p className="lrn-dialog-copy">{count ? `该分类下还有 ${count} 条记录，请先把记录移动到其他分类。` : "分类为空，可以安全删除。"}</p>;
    confirmLabel = count ? "知道了" : "确认删除";
  } else if (dialog.kind === "delete-album") {
    title = "删除这个专辑？";
    content = <p className="lrn-dialog-copy">专辑中的记录会保留，并移至“未加入专辑”。</p>;
    confirmLabel = "确认删除";
  } else if (dialog.kind === "import") {
    title = "选择备份文件";
    content = <><div className="lrn-backup-file"><span><Icon name="file" size={24} /></span><div><strong>LiRecord_Note_备份.json</strong><small>格式版本 1 · 包含 {state.records.length} 条记录</small></div><Icon name="check" size={18} /></div><p className="lrn-dialog-help">导入前会校验文件，不会覆盖现有记录。</p></>;
    confirmLabel = "导入备份";
  } else if (dialog.kind === "discard") {
    title = "放弃未保存的修改？";
    content = <p className="lrn-dialog-copy">当前输入仍保存在草稿中，下次进入可继续编辑。</p>;
    confirmLabel = "放弃修改";
  }
  return <div className="lrn-dialog-backdrop" onClick={close}><div className={`lrn-dialog ${confirmLabel ? "" : "actions"}`} onClick={event => event.stopPropagation()}><div className="lrn-dialog-handle" /><div className="lrn-dialog-header"><h2>{title}</h2><button onClick={close} aria-label="关闭"><Icon name="close" size={18} /></button></div>{content}{confirmLabel && <div className="lrn-dialog-actions"><button className="lrn-button secondary" onClick={close}>取消</button><button className={`lrn-button ${dialog.kind.startsWith("delete") ? "danger" : "primary"}`} onClick={confirmDialog}>{confirmLabel}</button></div>}</div></div>;
}

const screenMeta: Record<Screen, { title: string; description: string; tips: string[] }> = {
  home: { title: "首页", description: "创作库概览、最近记录与快捷新增。", tips: ["点击搜索进入搜索页", "切换全部 / 图片 / 视频", "点击记录卡片查看详情"] },
  images: { title: "图片记录", description: "双列封面网格，突出作品视觉识别。", tips: ["点击分类或专辑筛选", "右下角按钮快速新增", "点击封面查看完整提示词"] },
  videos: { title: "视频记录", description: "列表布局展示作品入口，不内置播放器。", tips: ["点击记录查看详情", "通过外部应用打开视频", "可按分类与专辑组合筛选"] },
  editor: { title: "新增 / 编辑", description: "单页表单，降低链接与提示词录入成本。", tips: ["标题、链接、提示词、分类必填", "专辑允许留空", "点击保存体验校验反馈"] },
  detail: { title: "记录详情", description: "集中查看作品链接与完整提示词。", tips: ["一键复制提示词", "打开原始作品链接", "右上角可编辑或删除"] },
  categories: { title: "分类", description: "图片与视频共用的轻量分类管理。", tips: ["点击分类查看收录记录", "支持新建与重命名", "非空分类不可直接删除"] },
  albums: { title: "专辑", description: "围绕主题组织记录，一条记录一张专辑。", tips: ["点击专辑查看记录", "删除专辑不会删除记录", "可新建、重命名和删除"] },
  settings: { title: "设置与备份", description: "本地数据说明、备份入口和主题切换。", tips: ["导出与导入为原型演示", "可切换深色主题", "明确无账号、无云端上传"] },
  search: { title: "搜索", description: "按标题、链接或提示词片段找回记录。", tips: ["点击推荐关键词体验搜索", "英文搜索忽略大小写", "无结果时提供清除入口"] },
  empty: { title: "空状态", description: "首次使用或无筛选结果时的引导页面。", tips: ["清晰说明页面用途", "提供单一主要操作", "保持轻量、无压迫感"] },
  collection: { title: "分类 / 专辑详情", description: "展示某个分类或专辑下的全部创作。", tips: ["显示图片与视频数量", "支持返回管理页面", "右上角进入重命名或删除"] },
};

const navItems: { screen: Screen; label: string; icon: IconName; group: string }[] = [
  { screen: "home", label: "首页", icon: "home", group: "核心页面" },
  { screen: "images", label: "图片记录", icon: "image", group: "核心页面" },
  { screen: "videos", label: "视频记录", icon: "video", group: "核心页面" },
  { screen: "editor", label: "新增 / 编辑", icon: "edit", group: "核心页面" },
  { screen: "detail", label: "记录详情", icon: "file", group: "核心页面" },
  { screen: "categories", label: "分类", icon: "folder", group: "组织与管理" },
  { screen: "albums", label: "专辑", icon: "album", group: "组织与管理" },
  { screen: "settings", label: "设置与备份", icon: "settings", group: "组织与管理" },
  { screen: "search", label: "搜索", icon: "search", group: "辅助状态" },
  { screen: "empty", label: "空状态", icon: "grid", group: "辅助状态" },
];

export default function LiRecordPrototype() {
  const { tokens } = useHostTheme();
  const [state, setState] = useCanvasState<PrototypeState>("lirecord-note-prototype-v1", initialState);
  const update = (patch: Partial<PrototypeState>) => setState(previous => ({ ...previous, ...patch }));
  const navigate = (screen: Screen) => update({ screen, toast: "", dialog: null });
  const openEditor = (type: RecordType, record?: CreationRecord) => update({ screen: "editor", toast: "", showErrors: false, dialog: null, draft: record ? { type: record.type, title: record.title, url: record.url, prompt: record.prompt, categoryId: record.categoryId, albumId: record.albumId, editingId: record.id } : { ...emptyDraft, type, categoryId: state.categories[0]?.id || "" } });
  const openRecord = (id: string) => update({ screen: "detail", selectedRecordId: id, toast: "" });

  const saveRecord = () => {
    const draft = state.draft;
    if (!draft.title.trim() || !/^https?:\/\/.+\..+/i.test(draft.url.trim()) || !draft.prompt.trim() || !draft.categoryId) {
      update({ showErrors: true, toast: "请先完善必填内容" });
      return;
    }
    if (draft.editingId) {
      update({ records: state.records.map(record => record.id === draft.editingId ? { ...record, title: draft.title.trim(), url: draft.url.trim(), prompt: draft.prompt.trim(), categoryId: draft.categoryId, albumId: draft.albumId, updated: "刚刚" } : record), screen: "detail", selectedRecordId: draft.editingId, showErrors: false, toast: "记录已更新" });
    } else {
      const nextId = Math.max(0, ...state.records.map(record => Number(record.id.replace(/\D/g, "")) || 0)) + 1;
      const record: CreationRecord = { id: `r${nextId}`, type: draft.type, title: draft.title.trim(), url: draft.url.trim(), prompt: draft.prompt.trim(), categoryId: draft.categoryId, albumId: draft.albumId, created: "2026-11-29", updated: "刚刚" };
      update({ records: [record, ...state.records], screen: "detail", selectedRecordId: record.id, showErrors: false, toast: "记录已保存" });
    }
  };

  const confirmDialog = () => {
    const dialog = state.dialog;
    if (!dialog) return;
    if (dialog.kind === "category-form" || dialog.kind === "album-form") {
      const isCategory = dialog.kind === "category-form";
      const items = isCategory ? state.categories : state.albums;
      const name = state.dialogValue.trim();
      if (!name) { update({ toast: `请输入${isCategory ? "分类" : "专辑"}名称` }); return; }
      if (items.some(item => item.name.toLowerCase() === name.toLowerCase() && item.id !== dialog.id)) { update({ toast: "名称已存在，请换一个名称" }); return; }
      const tones: AccentTone[] = ["violet", "blue", "green", "amber"];
      if (dialog.mode === "create") {
        const id = `${isCategory ? "c" : "a"}${Math.max(0, ...items.map(item => Number(item.id.replace(/\D/g, "")) || 0)) + 1}`;
        if (isCategory) update({ categories: [...state.categories, { id, name, tone: tones[items.length % tones.length] }], dialog: null, dialogValue: "", toast: "分类已创建" });
        else update({ albums: [...state.albums, { id, name, tone: tones[items.length % tones.length] }], dialog: null, dialogValue: "", toast: "专辑已创建" });
      } else if (isCategory) {
        update({ categories: state.categories.map(item => item.id === dialog.id ? { ...item, name } : item), dialog: null, dialogValue: "", toast: "名称已更新" });
      } else {
        update({ albums: state.albums.map(item => item.id === dialog.id ? { ...item, name } : item), dialog: null, dialogValue: "", toast: "名称已更新" });
      }
      return;
    }
    if (dialog.kind === "delete-record") {
      update({ records: state.records.filter(record => record.id !== dialog.id), dialog: null, screen: "images", toast: "记录已删除" });
      return;
    }
    if (dialog.kind === "delete-category") {
      const count = state.records.filter(record => record.categoryId === dialog.id).length;
      if (count) { update({ dialog: null, toast: "请先移动分类中的记录" }); return; }
      update({ categories: state.categories.filter(item => item.id !== dialog.id), dialog: null, toast: "分类已删除" });
      return;
    }
    if (dialog.kind === "delete-album") {
      update({ albums: state.albums.filter(item => item.id !== dialog.id), records: state.records.map(record => record.albumId === dialog.id ? { ...record, albumId: "" } : record), dialog: null, toast: "专辑已删除，记录已保留" });
      return;
    }
    if (dialog.kind === "import") { update({ dialog: null, toast: "原型演示：备份校验通过，导入完成" }); return; }
    if (dialog.kind === "discard") { update({ dialog: null, screen: "home", toast: "草稿已保留" }); return; }
    update({ dialog: null });
  };

  const palette = state.theme === "light" ? {
    bg: "#F6F7FB", card: "#FFFFFF", text: "#191C2D", sub: "#767C92", faint: "#A2A7B8", line: "#E9EBF3", soft: "#F0F2F8", primary: "#6558E8", primarySoft: "#EEEBFF", onPrimary: "#FFFFFF", success: "#2E9D76", successSoft: "#E7F6F0", danger: "#D95563", dangerSoft: "#FCECEF", blue: "#4F7DF3", blueSoft: "#EBF1FF", amber: "#D89035", amberSoft: "#FFF4E2", green: "#3D9B7A", greenSoft: "#E7F5EF",
  } : {
    bg: "#11131C", card: "#1A1D29", text: "#F4F5FB", sub: "#A1A7BA", faint: "#6D7387", line: "#2B2F40", soft: "#222635", primary: "#9287FF", primarySoft: "#2A264A", onPrimary: "#141226", success: "#65C7A4", successSoft: "#19352D", danger: "#F08A96", dangerSoft: "#3B2229", blue: "#82A6FF", blueSoft: "#1E2B49", amber: "#F0BC72", amberSoft: "#3A2F20", green: "#6BC5A4", greenSoft: "#19352D",
  };
  const rootStyle = {
    "--lrn-bg": palette.bg, "--lrn-card": palette.card, "--lrn-text": palette.text, "--lrn-sub": palette.sub, "--lrn-faint": palette.faint,
    "--lrn-line": palette.line, "--lrn-soft": palette.soft, "--lrn-primary": palette.primary, "--lrn-primary-soft": palette.primarySoft,
    "--lrn-on-primary": palette.onPrimary, "--lrn-success": palette.success, "--lrn-success-soft": palette.successSoft,
    "--lrn-danger": palette.danger, "--lrn-danger-soft": palette.dangerSoft, "--lrn-blue": palette.blue, "--lrn-blue-soft": palette.blueSoft,
    "--lrn-amber": palette.amber, "--lrn-amber-soft": palette.amberSoft, "--lrn-green": palette.green, "--lrn-green-soft": palette.greenSoft,
    "--host-bg": tokens.bg.editor, "--host-panel": tokens.bg.elevated, "--host-text": tokens.text.primary, "--host-sub": tokens.text.secondary,
    "--host-line": tokens.stroke.tertiary, "--host-soft": tokens.fill.tertiary, "--host-accent": tokens.accent.control,
    background: tokens.bg.editor, color: tokens.text.primary,
  } as React.CSSProperties;

  const activeMeta = screenMeta[state.screen];
  const mainNavScreens: Screen[] = ["home", "images", "videos", "categories", "albums", "empty"];
  const hasBottomNav = mainNavScreens.includes(state.screen);

  const renderScreen = () => {
    switch (state.screen) {
      case "home": return <HomeScreen state={state} update={update} navigate={navigate} openEditor={openEditor} openRecord={openRecord} />;
      case "images": return <RecordListScreen type="image" state={state} update={update} openEditor={openEditor} openRecord={openRecord} />;
      case "videos": return <RecordListScreen type="video" state={state} update={update} openEditor={openEditor} openRecord={openRecord} />;
      case "editor": return <EditorScreen state={state} update={update} onBack={() => update({ dialog: { kind: "discard" } })} onSave={saveRecord} />;
      case "detail": return <DetailScreen state={state} update={update} onBack={() => update({ screen: "home" })} onEdit={() => { const record = state.records.find(item => item.id === state.selectedRecordId); if (record) openEditor(record.type, record); }} onOpenLink={() => update({ toast: "原型演示：将在系统浏览器中打开链接" })} />;
      case "categories": return <CategoryScreen state={state} update={update} />;
      case "albums": return <AlbumScreen state={state} update={update} />;
      case "settings": return <SettingsScreen state={state} update={update} />;
      case "search": return <SearchScreen state={state} update={update} openRecord={openRecord} />;
      case "empty": return <><AppBar title="图片记录" subtitle="还没有记录" right={<button className="lrn-icon-button filled" onClick={() => openEditor("image")} aria-label="新增记录"><Icon name="plus" /></button>} /><EmptyState type="image" onAdd={() => openEditor("image")} /></>;
      case "collection": return <CollectionScreen state={state} update={update} openRecord={openRecord} openEditor={openEditor} />;
    }
  };

  return (
    <div className={`lrn-prototype ${state.theme}`} style={rootStyle}>
      <style>{styles}</style>
      <header className="lrn-canvas-header">
        <div className="lrn-canvas-title"><BrandMark size={38} /><div><h1>LiRecord Note <span>UI 原型</span></h1><p>Android · 本地离线 · 高保真交互预览</p></div></div>
        <div className="lrn-canvas-actions"><button onClick={() => update({ theme: state.theme === "light" ? "dark" : "light" })}><Icon name={state.theme === "light" ? "moon" : "sun"} size={16} />{state.theme === "light" ? "深色预览" : "浅色预览"}</button><button onClick={() => setState({ ...initialState, theme: state.theme })}><Icon name="reset" size={16} />重置原型</button></div>
      </header>
      <div className="lrn-workspace">
        <aside className="lrn-side-panel lrn-nav-panel">
          <div className="lrn-panel-label">页面导航</div>
          {["核心页面", "组织与管理", "辅助状态"].map(group => <div className="lrn-nav-group" key={group}><p>{group}</p>{navItems.filter(item => item.group === group).map(item => <button key={item.screen} className={state.screen === item.screen ? "active" : ""} onClick={() => item.screen === "editor" ? openEditor("image") : navigate(item.screen)}><Icon name={item.icon} size={17} /><span>{item.label}</span>{state.screen === item.screen && <i />}</button>)}</div>)}
          <div className="lrn-nav-footer"><Icon name="shield" size={15} /><span>无网络请求<br />无外部素材依赖</span></div>
        </aside>
        <main className="lrn-stage">
          <div className="lrn-stage-label"><span>Pixel 8</span><i />390 × 844<i />Android 14</div>
          <div className="lrn-phone">
            <div className="lrn-phone-screen">
              <StatusBar />
              <div className="lrn-app-area">{renderScreen()}{hasBottomNav && <BottomNav active={state.screen} onNavigate={navigate} />}</div>
              {state.toast && <button className="lrn-toast" onClick={() => update({ toast: "" })}><Icon name="check" size={15} />{state.toast}</button>}
              <DialogLayer state={state} update={update} confirmDialog={confirmDialog} />
            </div>
          </div>
          <p className="lrn-stage-caption">点击手机内的按钮、卡片和输入框体验完整流程</p>
        </main>
        <aside className="lrn-side-panel lrn-inspector">
          <div className="lrn-panel-label">当前页面</div>
          <div className="lrn-inspector-heading"><span>{String(navItems.findIndex(item => item.screen === state.screen) + 1 || 11).padStart(2, "0")}</span><div><h2>{activeMeta.title}</h2><p>{activeMeta.description}</p></div></div>
          <div className="lrn-inspector-section"><h3>可交互操作</h3>{activeMeta.tips.map(tip => <div className="lrn-tip-row" key={tip}><Icon name="check" size={14} /><span>{tip}</span></div>)}</div>
          <div className="lrn-inspector-section"><h3>色彩系统</h3><div className="lrn-color-grid"><div><i style={{ background: palette.primary }} /><span>品牌蓝紫</span><small>{palette.primary}</small></div><div><i style={{ background: palette.bg, border: `1px solid ${palette.line}` }} /><span>页面背景</span><small>{palette.bg}</small></div><div><i style={{ background: palette.card, border: `1px solid ${palette.line}` }} /><span>卡片表面</span><small>{palette.card}</small></div><div><i style={{ background: palette.success }} /><span>本地安全</span><small>{palette.success}</small></div></div></div>
          <div className="lrn-inspector-section"><h3>设计规范</h3><div className="lrn-spec-list"><div><span>圆角</span><strong>12 / 20 / 48</strong></div><div><span>页面间距</span><strong>20 px</strong></div><div><span>卡片间距</span><strong>12 px</strong></div><div><span>触控高度</span><strong>≥ 44 px</strong></div><div><span>字体</span><strong>系统默认</strong></div></div></div>
          <div className="lrn-prototype-note"><Icon name="spark" size={17} /><p>封面为内嵌矢量插画。新增、编辑和分类管理可直接操作；备份与外部打开为流程演示。</p></div>
        </aside>
      </div>
    </div>
  );
}

const styles = `
.lrn-prototype{--lrn-radius:20px;min-height:100vh;padding:28px 32px 42px;font-family:Inter,"PingFang SC","Microsoft YaHei",system-ui,-apple-system,sans-serif;font-size:14px;line-height:1.5;transition:background .2s,color .2s}
.lrn-prototype *{box-sizing:border-box}
.lrn-prototype button,.lrn-prototype input,.lrn-prototype textarea{font:inherit}
.lrn-prototype button{cursor:pointer;border:0;color:inherit;background:none}
.lrn-prototype button:focus-visible,.lrn-prototype input:focus-visible,.lrn-prototype textarea:focus-visible{outline:2px solid var(--lrn-primary);outline-offset:2px}
.lrn-prototype h1,.lrn-prototype h2,.lrn-prototype h3,.lrn-prototype p{margin:0}
.lrn-icon{display:block;flex-shrink:0}
.lrn-canvas-header{max-width:1000px;margin:0 auto 26px;display:flex;align-items:center;justify-content:space-between;gap:20px}
.lrn-canvas-title{display:flex;align-items:center;gap:13px}
.lrn-canvas-title h1{font-size:22px;line-height:1.25;letter-spacing:-.4px}
.lrn-canvas-title h1 span{font-size:11px;font-weight:600;color:var(--host-accent);border:1px solid var(--host-line);padding:3px 7px;border-radius:6px;margin-left:7px;vertical-align:middle}
.lrn-canvas-title p{font-size:12px;color:var(--host-sub);margin-top:4px}
.lrn-canvas-actions{display:flex;gap:8px}
.lrn-canvas-actions button{display:flex;align-items:center;gap:7px;padding:9px 12px;border:1px solid var(--host-line);border-radius:10px;font-size:12px;color:var(--host-sub);background:var(--host-panel)}
.lrn-canvas-actions button:hover{color:var(--host-text);border-color:var(--host-accent)}
.lrn-workspace{max-width:1000px;margin:0 auto;display:grid;grid-template-columns:190px minmax(390px,430px) 280px;gap:28px;align-items:start;justify-content:center}
.lrn-side-panel{background:var(--host-panel);border:1px solid var(--host-line);border-radius:18px;padding:18px}
.lrn-nav-panel{position:sticky;top:24px}
.lrn-panel-label{font-size:10px;font-weight:700;letter-spacing:1.4px;color:var(--host-sub);text-transform:uppercase;margin-bottom:16px}
.lrn-nav-group{margin-bottom:17px}
.lrn-nav-group>p{font-size:10px;color:var(--host-sub);margin:0 0 6px 9px}
.lrn-nav-group>button{width:100%;display:flex;align-items:center;gap:10px;padding:9px 10px;border-radius:9px;color:var(--host-sub);font-size:12px;text-align:left;margin:2px 0;position:relative}
.lrn-nav-group>button:hover{background:var(--host-soft);color:var(--host-text)}
.lrn-nav-group>button.active{background:var(--lrn-primary-soft);color:var(--lrn-primary);font-weight:650}
.lrn-nav-group>button.active i{width:5px;height:5px;border-radius:50%;background:var(--lrn-primary);margin-left:auto}
.lrn-nav-footer{display:flex;gap:8px;padding-top:15px;border-top:1px solid var(--host-line);font-size:10px;line-height:1.6;color:var(--host-sub)}
.lrn-nav-footer .lrn-icon{color:var(--lrn-success);margin-top:2px}
.lrn-stage{display:flex;flex-direction:column;align-items:center;min-width:0}
.lrn-stage-label{display:flex;align-items:center;gap:9px;font-size:10px;letter-spacing:.3px;color:var(--host-sub);margin-bottom:12px}
.lrn-stage-label span{font-weight:700;color:var(--host-text)}
.lrn-stage-label i{width:3px;height:3px;border-radius:50%;background:var(--host-sub)}
.lrn-phone{width:390px;height:844px;padding:8px;border-radius:48px;background:#181A23;box-shadow:0 24px 60px rgba(18,20,35,.22),0 3px 10px rgba(18,20,35,.16);position:relative;flex-shrink:0}
.lrn-phone:before{content:"";position:absolute;top:17px;left:50%;transform:translateX(-50%);width:74px;height:19px;border-radius:12px;background:#181A23;z-index:30}
.lrn-phone-screen{height:100%;width:100%;border-radius:40px;overflow:hidden;background:var(--lrn-bg);color:var(--lrn-text);position:relative;display:flex;flex-direction:column}
.lrn-statusbar{height:35px;flex-shrink:0;display:flex;align-items:center;justify-content:space-between;padding:0 24px;font-size:11px;font-weight:700;position:relative;z-index:20;background:var(--lrn-bg)}
.lrn-status-icons{display:flex;align-items:center;gap:6px}
.lrn-signal{display:flex;align-items:flex-end;gap:1.5px;height:10px}
.lrn-signal i{width:2.5px;background:currentColor;border-radius:1px}.lrn-signal i:nth-child(1){height:4px}.lrn-signal i:nth-child(2){height:6px}.lrn-signal i:nth-child(3){height:8px}.lrn-signal i:nth-child(4){height:10px}
.lrn-wifi{width:12px;height:9px;border-top:2px solid currentColor;border-radius:50%;position:relative;transform:translateY(2px)}
.lrn-wifi:after{content:"";position:absolute;left:4px;top:-5px;width:4px;height:4px;border-radius:50%;background:currentColor}
.lrn-battery{width:18px;height:9px;border:1.3px solid currentColor;border-radius:2.5px;position:relative}.lrn-battery:after{content:"";position:absolute;inset:1.5px;right:4px;background:currentColor;border-radius:1px}
.lrn-app-area{flex:1;min-height:0;display:flex;flex-direction:column;position:relative}
.lrn-screen-scroll{flex:1;min-height:0;overflow-y:auto;overscroll-behavior:contain;scrollbar-width:none}
.lrn-screen-scroll::-webkit-scrollbar{display:none}
.lrn-page-content{padding:6px 20px 26px}
.lrn-appbar{min-height:69px;padding:13px 18px 10px 20px;display:flex;align-items:center;justify-content:space-between;gap:10px}
.lrn-appbar-left{display:flex;align-items:center;gap:7px;min-width:0}
.lrn-appbar h1{font-size:24px;line-height:1.25;letter-spacing:-.6px;font-weight:750}
.lrn-appbar p{font-size:11px;color:var(--lrn-sub);margin-top:3px}
.lrn-icon-button{width:40px;height:40px;border-radius:13px;display:flex;align-items:center;justify-content:center;color:var(--lrn-text);flex-shrink:0}
.lrn-icon-button:hover{background:var(--lrn-soft)}
.lrn-icon-button.filled{background:var(--lrn-primary);color:var(--lrn-on-primary);box-shadow:0 5px 12px color-mix(in srgb,var(--lrn-primary) 24%,transparent)}
.lrn-icon-button.glass{background:rgba(17,20,32,.36);color:#fff;backdrop-filter:blur(8px)}
.lrn-text-button{font-size:13px;font-weight:700;color:var(--lrn-primary);padding:10px 4px 10px 12px}
.lrn-brand-mark{display:inline-flex;align-items:center;justify-content:center;background:var(--lrn-primary);color:var(--lrn-on-primary);font-weight:800;font-size:19px;letter-spacing:-1.2px;position:relative;flex-shrink:0;overflow:hidden}
.lrn-brand-mark i{position:absolute;right:6px;bottom:6px;width:7px;height:7px;border-right:1.8px solid currentColor;border-bottom:1.8px solid currentColor;opacity:.8}
.lrn-home-header{padding:12px 20px 14px;display:flex;align-items:center;justify-content:space-between}
.lrn-brand-lockup{display:flex;align-items:center;gap:11px}.lrn-brand-lockup h1{font-size:19px;letter-spacing:-.5px;font-weight:780}.lrn-brand-lockup p{font-size:10px;color:var(--lrn-sub);margin-top:2px}
.lrn-searchbox{width:100%;min-height:45px;border:1px solid var(--lrn-line);background:var(--lrn-card);border-radius:14px;display:flex;align-items:center;gap:9px;padding:0 13px;color:var(--lrn-faint);text-align:left;font-size:12px}
.lrn-searchbox.active{color:var(--lrn-text);margin-bottom:20px}.lrn-searchbox input{border:0;outline:0;background:transparent;color:var(--lrn-text);width:100%;min-width:0}.lrn-searchbox input::placeholder{color:var(--lrn-faint)}
.lrn-library-card{margin-top:16px;background:var(--lrn-primary);color:var(--lrn-on-primary);border-radius:24px;padding:20px;position:relative;overflow:hidden}
.lrn-library-orbit{position:absolute;border:1px solid rgba(255,255,255,.17);border-radius:50%;pointer-events:none}.lrn-library-orbit.one{width:150px;height:150px;right:-57px;top:-58px}.lrn-library-orbit.two{width:98px;height:98px;right:-26px;top:-28px}
.lrn-library-top{display:flex;align-items:flex-start;justify-content:space-between;position:relative}.lrn-eyebrow{font-size:8px;font-weight:700;letter-spacing:1.5px;opacity:.65}.lrn-library-top h2{font-size:22px;margin-top:4px;letter-spacing:-.5px}
.lrn-local-pill{display:flex;align-items:center;gap:4px;font-size:9px;padding:5px 7px;border-radius:20px;background:rgba(255,255,255,.14);white-space:nowrap}
.lrn-library-stats{display:grid;grid-template-columns:repeat(3,1fr);margin:22px 0 18px;position:relative}.lrn-library-stats>div{display:flex;flex-direction:column;border-right:1px solid rgba(255,255,255,.16);padding-left:16px}.lrn-library-stats>div:first-child{padding-left:0}.lrn-library-stats>div:last-child{border:0}.lrn-library-stats strong{font-size:27px;line-height:1.1;letter-spacing:-1px}.lrn-library-stats span{font-size:9px;opacity:.7;margin-top:5px}
.lrn-quick-actions{display:grid;grid-template-columns:1fr 1fr;gap:9px}.lrn-quick-actions button{height:40px;border-radius:12px;background:rgba(255,255,255,.14);display:flex;align-items:center;justify-content:center;gap:7px;font-size:11px;font-weight:650}.lrn-quick-actions button:hover{background:rgba(255,255,255,.22)}
.lrn-section-heading{display:flex;align-items:center;justify-content:space-between;margin:24px 0 13px}.lrn-section-heading h2{font-size:16px;letter-spacing:-.2px}.lrn-section-heading button{display:flex;align-items:center;font-size:10px;color:var(--lrn-sub)}.lrn-section-heading>span{font-size:10px;color:var(--lrn-faint)}.lrn-section-heading.compact{margin:20px 0 10px}
.lrn-segmented{display:grid;grid-template-columns:repeat(3,1fr);padding:3px;background:var(--lrn-soft);border-radius:12px;margin-bottom:14px}.lrn-segmented button{height:32px;border-radius:9px;font-size:11px;color:var(--lrn-sub)}.lrn-segmented button.active{background:var(--lrn-card);color:var(--lrn-text);font-weight:700;box-shadow:0 1px 4px rgba(20,24,45,.06)}
.lrn-record-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
.lrn-record-card{padding:0;background:var(--lrn-card);border:1px solid var(--lrn-line);border-radius:17px;overflow:hidden;text-align:left;min-width:0;transition:transform .15s,border-color .15s}.lrn-record-card:hover{transform:translateY(-2px);border-color:color-mix(in srgb,var(--lrn-primary) 35%,var(--lrn-line))}
.lrn-record-cover{position:relative;aspect-ratio:1.43;overflow:hidden;background:var(--lrn-soft)}.lrn-artwork{display:block;width:100%;height:100%;object-fit:cover}
.lrn-type-badge{position:absolute;left:8px;top:8px;display:inline-flex;align-items:center;gap:3px;padding:4px 6px;border-radius:7px;font-size:8px;font-weight:700;background:rgba(255,255,255,.88);color:#35394B;backdrop-filter:blur(6px)}.lrn-type-badge.video{background:rgba(20,22,34,.62);color:#fff}
.lrn-record-card-body{padding:10px 10px 11px}.lrn-record-card h3{font-size:11px;line-height:1.45;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.lrn-record-meta{display:flex;align-items:center;gap:4px;font-size:8px;color:var(--lrn-sub);margin-top:6px;white-space:nowrap;overflow:hidden}.lrn-meta-divider{color:var(--lrn-faint)}
.lrn-dot{width:5px;height:5px;border-radius:50%;flex-shrink:0}.lrn-dot.violet{background:var(--lrn-primary)}.lrn-dot.blue{background:var(--lrn-blue)}.lrn-dot.green{background:var(--lrn-green)}.lrn-dot.amber{background:var(--lrn-amber)}
.lrn-local-note{display:flex;align-items:center;justify-content:center;gap:5px;font-size:9px;color:var(--lrn-faint);margin:22px 0 4px}
.lrn-bottom-nav{height:70px;flex-shrink:0;background:var(--lrn-card);border-top:1px solid var(--lrn-line);display:grid;grid-template-columns:repeat(5,1fr);padding:7px 7px 9px;z-index:10}.lrn-bottom-nav button{display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px;font-size:9px;color:var(--lrn-faint);border-radius:12px}.lrn-bottom-nav button.active{color:var(--lrn-primary);font-weight:700}.lrn-bottom-nav button.active .lrn-icon{stroke-width:2.2}
.lrn-fab{position:absolute;right:20px;bottom:22px;width:52px;height:52px;border-radius:18px;background:var(--lrn-primary);color:var(--lrn-on-primary);display:flex;align-items:center;justify-content:center;box-shadow:0 8px 20px color-mix(in srgb,var(--lrn-primary) 32%,transparent);z-index:9}
.lrn-list-content{padding-top:2px}.lrn-filter-row{display:flex;gap:7px;align-items:center;margin:14px 0 16px}.lrn-filter-chip{height:31px;padding:0 9px;border:1px solid var(--lrn-line);border-radius:10px;background:var(--lrn-card);display:flex;align-items:center;gap:4px;font-size:9px;color:var(--lrn-sub);white-space:nowrap}.lrn-filter-chip .lrn-icon{transform:rotate(90deg)}.lrn-filter-chip.selected{color:var(--lrn-primary);border-color:color-mix(in srgb,var(--lrn-primary) 35%,var(--lrn-line));background:var(--lrn-primary-soft)}.lrn-filter-clear{font-size:9px;color:var(--lrn-primary);margin-left:auto}
.lrn-video-list{display:flex;flex-direction:column;gap:10px}.lrn-video-row{width:100%;display:flex;align-items:center;gap:11px;background:var(--lrn-card);border:1px solid var(--lrn-line);border-radius:16px;padding:9px;text-align:left}.lrn-video-cover{width:100px;height:76px;border-radius:11px;overflow:hidden;position:relative;flex-shrink:0}.lrn-play-mini{position:absolute;right:5px;bottom:5px;width:22px;height:22px;border-radius:8px;background:rgba(16,18,30,.55);color:#fff;display:flex;align-items:center;justify-content:center}.lrn-video-info{min-width:0;flex:1}.lrn-video-info h3{font-size:12px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.lrn-video-info p{font-size:9px;color:var(--lrn-sub);margin-top:5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.lrn-video-info>span{display:block;font-size:8px;color:var(--lrn-faint);margin-top:6px}.lrn-row-chevron{color:var(--lrn-faint);margin-right:2px}
.lrn-empty-state{min-height:390px;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:28px 24px}.lrn-empty-state.small{min-height:330px}.lrn-empty-art{width:130px;height:112px;position:relative;margin-bottom:18px}.lrn-empty-card{position:absolute;width:72px;height:86px;border-radius:16px;display:flex;align-items:center;justify-content:center}.lrn-empty-card.back{left:15px;top:10px;background:var(--lrn-primary-soft);transform:rotate(-12deg);border:1px solid color-mix(in srgb,var(--lrn-primary) 18%,transparent)}.lrn-empty-card.front{right:17px;top:6px;background:var(--lrn-card);color:var(--lrn-primary);transform:rotate(8deg);border:1px solid var(--lrn-line);box-shadow:0 10px 22px rgba(38,35,82,.09)}.lrn-empty-spark{position:absolute;right:6px;top:-3px;color:var(--lrn-amber)}.lrn-empty-state h2{font-size:17px;letter-spacing:-.3px}.lrn-empty-state p{font-size:11px;line-height:1.8;color:var(--lrn-sub);margin:9px 0 20px}
.lrn-button{min-height:42px;padding:0 16px;border-radius:13px;display:inline-flex;align-items:center;justify-content:center;gap:7px;font-size:12px;font-weight:700;white-space:nowrap}.lrn-button.primary{background:var(--lrn-primary);color:var(--lrn-on-primary)}.lrn-button.secondary{background:var(--lrn-soft);color:var(--lrn-text);border:1px solid var(--lrn-line)}.lrn-button.danger{background:var(--lrn-danger);color:#fff}.lrn-button.large{width:100%;height:48px;font-size:13px}
.lrn-editor-screen,.lrn-detail-screen{flex:1;min-height:0;display:flex;flex-direction:column}.lrn-editor-scroll{padding-bottom:20px}.lrn-type-switch{display:grid;grid-template-columns:1fr 1fr;gap:9px;margin:4px 0 22px}.lrn-type-switch button{height:48px;border:1px solid var(--lrn-line);border-radius:14px;background:var(--lrn-card);display:flex;align-items:center;justify-content:center;gap:7px;font-size:12px;color:var(--lrn-sub)}.lrn-type-switch button.active{background:var(--lrn-primary-soft);border-color:color-mix(in srgb,var(--lrn-primary) 45%,var(--lrn-line));color:var(--lrn-primary);font-weight:700}.lrn-type-switch button:disabled{cursor:default}
.lrn-form-field{margin-bottom:18px}.lrn-form-field label{display:block;font-size:11px;font-weight:700;margin-bottom:7px}.lrn-form-field label em{color:var(--lrn-danger);font-style:normal}.lrn-label-row{display:flex;align-items:center;justify-content:space-between}.lrn-label-row>span{font-size:9px;color:var(--lrn-faint);margin-bottom:7px}.lrn-form-field>input,.lrn-form-field textarea,.lrn-dialog-field input{width:100%;border:1px solid var(--lrn-line);background:var(--lrn-card);color:var(--lrn-text);border-radius:13px;padding:12px 13px;font-size:12px;outline:none}.lrn-form-field>input{height:46px}.lrn-form-field textarea{resize:vertical;min-height:126px;line-height:1.7}.lrn-form-field input::placeholder,.lrn-form-field textarea::placeholder,.lrn-dialog-field input::placeholder{color:var(--lrn-faint)}.lrn-form-field .invalid,.lrn-input-with-icon.invalid{border-color:var(--lrn-danger)!important}.lrn-input-with-icon{height:46px;display:flex;align-items:center;gap:8px;border:1px solid var(--lrn-line);background:var(--lrn-card);border-radius:13px;padding:0 12px;color:var(--lrn-faint)}.lrn-input-with-icon input{border:0;outline:0;background:transparent;color:var(--lrn-text);width:100%;min-width:0;font-size:11px}.lrn-field-help,.lrn-field-error{display:block;font-size:9px;margin-top:6px;color:var(--lrn-faint)}.lrn-field-error{color:var(--lrn-danger)}
.lrn-select-field{width:100%;height:47px;border:1px solid var(--lrn-line);background:var(--lrn-card);border-radius:13px;padding:0 12px;display:flex;align-items:center;gap:9px;text-align:left;font-size:12px}.lrn-select-field>span:nth-child(2){flex:1}.lrn-select-field .placeholder{color:var(--lrn-faint)}.lrn-select-field>.lrn-icon{color:var(--lrn-faint);transform:rotate(90deg)}.lrn-select-icon{width:28px;height:28px;border-radius:9px;display:flex;align-items:center;justify-content:center;flex-shrink:0}.lrn-select-icon.violet{background:var(--lrn-primary-soft);color:var(--lrn-primary)}.lrn-select-icon.blue{background:var(--lrn-blue-soft);color:var(--lrn-blue)}.lrn-select-icon.green{background:var(--lrn-green-soft);color:var(--lrn-green)}.lrn-select-icon.amber{background:var(--lrn-amber-soft);color:var(--lrn-amber)}.lrn-select-icon.empty{background:var(--lrn-soft);color:var(--lrn-faint)}
.lrn-editor-tip{display:flex;align-items:flex-start;gap:8px;padding:12px;border-radius:13px;background:var(--lrn-primary-soft);color:var(--lrn-primary);margin-top:22px}.lrn-editor-tip p{font-size:10px;line-height:1.7}.lrn-editor-footer{padding:12px 20px 18px;border-top:1px solid var(--lrn-line);background:var(--lrn-card)}
.lrn-detail-cover{height:254px;position:relative;overflow:hidden}.lrn-detail-cover-actions{position:absolute;left:14px;right:14px;top:12px;display:flex;align-items:center;justify-content:space-between}.lrn-detail-cover>.lrn-type-badge{left:18px;top:auto;bottom:16px}.lrn-detail-content{padding-top:18px}.lrn-detail-content>h1{font-size:23px;line-height:1.35;letter-spacing:-.6px}.lrn-detail-time{font-size:10px;color:var(--lrn-faint);margin-top:7px}.lrn-detail-tags{display:flex;gap:7px;margin:15px 0 23px;flex-wrap:wrap}.lrn-detail-tags button{display:flex;align-items:center;gap:5px;padding:6px 9px;border-radius:9px;background:var(--lrn-soft);font-size:9px;color:var(--lrn-sub)}
.lrn-detail-section{margin-bottom:22px}.lrn-detail-section-title{display:flex;align-items:center;justify-content:space-between;margin-bottom:9px}.lrn-detail-section-title h2{font-size:13px}.lrn-detail-section-title button{display:flex;align-items:center;gap:4px;font-size:10px;color:var(--lrn-primary)}.lrn-link-card{width:100%;display:flex;align-items:center;gap:10px;padding:12px;background:var(--lrn-card);border:1px solid var(--lrn-line);border-radius:14px;text-align:left}.lrn-link-icon{width:35px;height:35px;border-radius:11px;background:var(--lrn-blue-soft);color:var(--lrn-blue);display:flex;align-items:center;justify-content:center;flex-shrink:0}.lrn-link-card>span:nth-child(2){min-width:0;flex:1}.lrn-link-card strong{display:block;font-size:10px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.lrn-link-card small{display:block;font-size:8px;color:var(--lrn-faint);margin-top:4px}.lrn-link-card>.lrn-icon{color:var(--lrn-faint)}
.lrn-prompt-card{padding:15px;border:1px solid var(--lrn-line);background:var(--lrn-card);border-radius:14px;font-size:11px;line-height:1.85;color:var(--lrn-sub);white-space:pre-wrap;word-break:break-word;user-select:text}.lrn-detail-info{display:flex;justify-content:space-between;font-size:8px;color:var(--lrn-faint);padding:4px 1px 10px}.lrn-detail-footer{display:grid;grid-template-columns:100px 1fr;gap:10px;padding:12px 20px 18px;border-top:1px solid var(--lrn-line);background:var(--lrn-card)}
.lrn-summary-strip{display:flex;align-items:center;gap:12px;padding:15px;border-radius:17px;background:var(--lrn-card);border:1px solid var(--lrn-line);margin-top:4px}.lrn-summary-icon{width:42px;height:42px;border-radius:13px;background:var(--lrn-primary-soft);color:var(--lrn-primary);display:flex;align-items:center;justify-content:center}.lrn-summary-icon.album{background:var(--lrn-blue-soft);color:var(--lrn-blue)}.lrn-summary-strip strong{font-size:13px}.lrn-summary-strip p{font-size:9px;color:var(--lrn-sub);margin-top:3px}
.lrn-management-list{display:flex;flex-direction:column;gap:9px}.lrn-management-row{display:flex;align-items:center;background:var(--lrn-card);border:1px solid var(--lrn-line);border-radius:15px;padding:4px 5px 4px 4px}.lrn-management-main{display:flex;align-items:center;gap:10px;flex:1;min-width:0;padding:8px 6px;text-align:left}.lrn-category-icon{width:40px;height:40px;border-radius:12px;display:flex;align-items:center;justify-content:center;flex-shrink:0}.lrn-category-icon.violet{background:var(--lrn-primary-soft);color:var(--lrn-primary)}.lrn-category-icon.blue{background:var(--lrn-blue-soft);color:var(--lrn-blue)}.lrn-category-icon.green{background:var(--lrn-green-soft);color:var(--lrn-green)}.lrn-category-icon.amber{background:var(--lrn-amber-soft);color:var(--lrn-amber)}.lrn-management-name{flex:1;min-width:0}.lrn-management-name strong{display:block;font-size:12px}.lrn-management-name small{display:block;font-size:8px;color:var(--lrn-faint);margin-top:3px}.lrn-count-badge{min-width:25px;height:23px;padding:0 6px;border-radius:8px;background:var(--lrn-soft);color:var(--lrn-sub);display:flex;align-items:center;justify-content:center;font-size:9px}.lrn-management-main>.lrn-icon{color:var(--lrn-faint)}.lrn-more-button{width:32px;height:36px;display:flex;align-items:center;justify-content:center;color:var(--lrn-faint);border-radius:9px}.lrn-more-button:hover{background:var(--lrn-soft)}
.lrn-add-row{width:100%;height:46px;border:1px dashed color-mix(in srgb,var(--lrn-primary) 35%,var(--lrn-line));border-radius:14px;color:var(--lrn-primary);display:flex;align-items:center;justify-content:center;gap:6px;font-size:11px;margin-top:12px}.lrn-inline-note{display:flex;gap:7px;align-items:flex-start;margin:18px 4px 0;color:var(--lrn-faint);font-size:9px;line-height:1.7}.lrn-inline-note .lrn-icon{margin-top:1px}
.lrn-collection-hero{display:flex;align-items:center;gap:14px;padding:18px;border-radius:19px;margin:4px 0 18px}.lrn-collection-hero>span{width:52px;height:52px;border-radius:16px;display:flex;align-items:center;justify-content:center;background:rgba(255,255,255,.55)}.lrn-collection-hero.violet{background:var(--lrn-primary-soft);color:var(--lrn-primary)}.lrn-collection-hero.blue{background:var(--lrn-blue-soft);color:var(--lrn-blue)}.lrn-collection-hero.green{background:var(--lrn-green-soft);color:var(--lrn-green)}.lrn-collection-hero.amber{background:var(--lrn-amber-soft);color:var(--lrn-amber)}.lrn-collection-hero small{font-size:8px;opacity:.8}.lrn-collection-hero h2{font-size:19px;margin-top:1px}.lrn-collection-hero p{font-size:9px;opacity:.8;margin-top:4px}
.lrn-keyword-list{display:flex;gap:8px;flex-wrap:wrap}.lrn-keyword-list button{display:flex;align-items:center;gap:5px;padding:8px 11px;border-radius:11px;background:var(--lrn-card);border:1px solid var(--lrn-line);font-size:10px;color:var(--lrn-sub)}.lrn-search-tip{margin-top:55px;text-align:center;color:var(--lrn-primary)}.lrn-search-tip .lrn-icon{margin:0 auto 12px}.lrn-search-tip h3{font-size:15px}.lrn-search-tip p{font-size:10px;color:var(--lrn-sub);margin-top:7px}.lrn-result-count{font-size:10px;color:var(--lrn-sub);margin:0 0 12px 2px}
.lrn-settings-brand{text-align:center;padding:16px 0 24px}.lrn-settings-brand h2{font-size:18px;margin-top:11px}.lrn-settings-brand p{font-size:9px;color:var(--lrn-faint);margin-top:3px}.lrn-privacy-card{display:flex;align-items:center;gap:11px;padding:15px 13px;border-radius:17px;background:var(--lrn-success-soft);margin-bottom:22px}.lrn-privacy-icon{width:40px;height:40px;border-radius:12px;background:var(--lrn-card);color:var(--lrn-success);display:flex;align-items:center;justify-content:center;flex-shrink:0}.lrn-privacy-card>div{flex:1}.lrn-privacy-card h3{font-size:11px;color:var(--lrn-success)}.lrn-privacy-card p{font-size:8px;line-height:1.7;color:var(--lrn-sub);margin-top:3px}.lrn-status-dot{width:7px;height:7px;border-radius:50%;background:var(--lrn-success);flex-shrink:0}
.lrn-settings-group{margin-bottom:21px}.lrn-settings-group>h2{font-size:10px;color:var(--lrn-faint);font-weight:600;margin:0 0 8px 4px}.lrn-settings-group>button{width:100%;display:flex;align-items:center;gap:10px;padding:11px 12px;background:var(--lrn-card);border:1px solid var(--lrn-line);border-bottom:0;text-align:left}.lrn-settings-group>button:nth-of-type(1){border-radius:15px 15px 0 0}.lrn-settings-group>button:nth-of-type(2){border-radius:0 0 15px 15px;border-bottom:1px solid var(--lrn-line)}.lrn-settings-group>button:only-of-type{border-radius:15px;border-bottom:1px solid var(--lrn-line)}.lrn-setting-icon{width:33px;height:33px;border-radius:10px;background:var(--lrn-soft);color:var(--lrn-sub);display:flex;align-items:center;justify-content:center;flex-shrink:0}.lrn-settings-group>button>span:nth-child(2){flex:1}.lrn-settings-group strong{display:block;font-size:11px}.lrn-settings-group small{display:block;font-size:8px;color:var(--lrn-faint);margin-top:3px}.lrn-settings-group>button>.lrn-icon{color:var(--lrn-faint)}
.lrn-switch{width:38px;height:23px;border-radius:20px;background:var(--lrn-line);padding:3px;transition:background .2s}.lrn-switch i{display:block;width:17px;height:17px;border-radius:50%;background:#fff;box-shadow:0 1px 3px rgba(0,0,0,.15);transition:transform .2s}.lrn-switch.on{background:var(--lrn-primary)}.lrn-switch.on i{transform:translateX(15px)}
.lrn-settings-footer{text-align:center;font-size:9px;line-height:1.8;color:var(--lrn-faint);margin:28px 0 4px}
.lrn-toast{position:absolute;left:50%;bottom:84px;transform:translateX(-50%);max-width:calc(100% - 36px);padding:11px 15px;border-radius:13px;background:#222638;color:#fff;display:flex;align-items:center;gap:7px;font-size:10px;box-shadow:0 8px 22px rgba(15,18,32,.25);z-index:60;white-space:nowrap;animation:lrn-toast-in .2s ease-out}.lrn-toast .lrn-icon{color:#8FE0BE}
@keyframes lrn-toast-in{from{opacity:0;transform:translate(-50%,8px)}to{opacity:1;transform:translate(-50%,0)}}
.lrn-dialog-backdrop{position:absolute;inset:0;background:rgba(13,16,28,.42);backdrop-filter:blur(2px);z-index:50;display:flex;align-items:flex-end;animation:lrn-fade-in .15s ease-out}.lrn-dialog{width:100%;background:var(--lrn-card);border-radius:24px 24px 0 0;padding:9px 20px 22px;box-shadow:0 -12px 35px rgba(15,18,32,.14);animation:lrn-sheet-in .2s ease-out;max-height:78%;overflow-y:auto}.lrn-dialog-handle{width:34px;height:4px;border-radius:4px;background:var(--lrn-line);margin:0 auto 13px}.lrn-dialog-header{display:flex;align-items:center;justify-content:space-between;margin-bottom:16px}.lrn-dialog-header h2{font-size:17px;letter-spacing:-.3px}.lrn-dialog-header button{width:30px;height:30px;border-radius:9px;background:var(--lrn-soft);color:var(--lrn-sub);display:flex;align-items:center;justify-content:center}.lrn-dialog-field label{display:block;font-size:10px;font-weight:700;margin-bottom:7px}.lrn-dialog-field input{height:46px}.lrn-dialog-help{font-size:9px;color:var(--lrn-faint);line-height:1.7;margin-top:10px}.lrn-dialog-copy{font-size:11px;line-height:1.8;color:var(--lrn-sub);margin:0 0 6px}.lrn-dialog-actions{display:grid;grid-template-columns:1fr 1.4fr;gap:9px;margin-top:22px}.lrn-picker-list{display:flex;flex-direction:column;gap:5px;margin:-4px 0 4px}.lrn-picker-list button{display:flex;align-items:center;gap:10px;padding:9px 7px;border-radius:12px;text-align:left;font-size:12px}.lrn-picker-list button:hover{background:var(--lrn-soft)}.lrn-picker-list button>span:nth-child(2){flex:1}.lrn-picker-list button>.lrn-icon{color:var(--lrn-primary)}
.lrn-action-list{display:flex;flex-direction:column;gap:5px;margin-bottom:8px}.lrn-action-list button{display:flex;align-items:center;gap:11px;padding:13px 12px;border-radius:12px;font-size:12px;text-align:left}.lrn-action-list button:hover{background:var(--lrn-soft)}.lrn-action-list button.danger{color:var(--lrn-danger)}.lrn-backup-file{display:flex;align-items:center;gap:11px;padding:13px;border:1px solid color-mix(in srgb,var(--lrn-primary) 30%,var(--lrn-line));background:var(--lrn-primary-soft);border-radius:14px}.lrn-backup-file>span{color:var(--lrn-primary)}.lrn-backup-file>div{flex:1;min-width:0}.lrn-backup-file strong{display:block;font-size:10px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.lrn-backup-file small{display:block;font-size:8px;color:var(--lrn-sub);margin-top:4px}.lrn-backup-file>.lrn-icon{color:var(--lrn-primary)}
@keyframes lrn-fade-in{from{opacity:0}to{opacity:1}}@keyframes lrn-sheet-in{from{transform:translateY(24px);opacity:.4}to{transform:translateY(0);opacity:1}}
.lrn-inspector{position:sticky;top:24px}.lrn-inspector-heading{display:flex;gap:12px;align-items:flex-start;padding-bottom:17px;border-bottom:1px solid var(--host-line)}.lrn-inspector-heading>span{font-size:27px;line-height:1;font-weight:300;color:var(--host-accent);letter-spacing:-1px}.lrn-inspector-heading h2{font-size:15px}.lrn-inspector-heading p{font-size:10px;line-height:1.7;color:var(--host-sub);margin-top:4px}.lrn-inspector-section{padding-top:17px}.lrn-inspector-section h3{font-size:10px;font-weight:700;color:var(--host-sub);margin-bottom:10px}.lrn-tip-row{display:flex;align-items:flex-start;gap:7px;font-size:10px;line-height:1.6;color:var(--host-sub);margin:7px 0}.lrn-tip-row .lrn-icon{color:var(--host-accent);margin-top:1px}.lrn-color-grid{display:grid;grid-template-columns:1fr 1fr;gap:9px}.lrn-color-grid>div{display:grid;grid-template-columns:20px 1fr;column-gap:7px;align-items:center}.lrn-color-grid i{width:20px;height:20px;border-radius:7px;grid-row:1/3}.lrn-color-grid span{font-size:9px}.lrn-color-grid small{font-size:8px;color:var(--host-sub);font-family:ui-monospace,monospace}.lrn-spec-list{display:flex;flex-direction:column;gap:7px}.lrn-spec-list>div{display:flex;justify-content:space-between;font-size:9px;color:var(--host-sub)}.lrn-spec-list strong{font-weight:600;color:var(--host-text)}.lrn-prototype-note{display:flex;align-items:flex-start;gap:8px;padding:12px;border-radius:12px;background:var(--host-soft);margin-top:20px;color:var(--host-sub)}.lrn-prototype-note .lrn-icon{color:var(--host-accent);margin-top:1px}.lrn-prototype-note p{font-size:9px;line-height:1.7}
.lrn-stage-caption{font-size:10px;color:var(--host-sub);margin-top:16px;text-align:center}
@media(max-width:1120px){.lrn-workspace{grid-template-columns:180px 410px;max-width:650px}.lrn-inspector{position:static;grid-column:1/-1;display:grid;grid-template-columns:1fr 1fr;gap:0 24px}.lrn-inspector>.lrn-panel-label{grid-column:1/-1}.lrn-inspector-heading{grid-column:1/-1}.lrn-prototype-note{grid-column:1/-1}.lrn-nav-panel{position:static}}
@media(max-width:700px){.lrn-prototype{padding:18px 12px 30px}.lrn-canvas-header{align-items:flex-start;flex-direction:column;gap:14px}.lrn-canvas-actions{width:100%}.lrn-canvas-actions button{flex:1;justify-content:center}.lrn-workspace{display:flex;flex-direction:column;align-items:stretch;gap:18px}.lrn-nav-panel{display:flex;gap:6px;overflow-x:auto;padding:10px;border-radius:14px}.lrn-nav-panel>.lrn-panel-label,.lrn-nav-group>p,.lrn-nav-footer{display:none}.lrn-nav-group{display:flex;gap:4px;margin:0}.lrn-nav-group>button{width:auto;white-space:nowrap;margin:0;padding:8px 10px}.lrn-nav-group>button.active i{display:none}.lrn-stage{align-items:center}.lrn-phone{width:min(390px,100%);height:820px;border-radius:42px}.lrn-phone-screen{border-radius:34px}.lrn-inspector{display:block}.lrn-stage-label{font-size:9px}.lrn-stage-caption{font-size:9px}}
`;
