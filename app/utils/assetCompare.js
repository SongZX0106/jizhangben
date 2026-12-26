const STORAGE_KEY = "asset_snapshots";
const SELECTED_KEY = "compare_selected_ids";

export function loadSnapshots() {
  try {
    const raw = uni.getStorageSync(STORAGE_KEY);
    const parsed = raw && typeof raw === "string" ? JSON.parse(raw) : raw;
    return Array.isArray(parsed) ? parsed : [];
  } catch (e) {
    return [];
  }
}

export function withTotals(snapshots) {
  const sorted = [...snapshots].sort((a, b) => {
    const dateCmp = b.date.localeCompare(a.date);
    if (dateCmp !== 0) return dateCmp;
    return (b.id || "").localeCompare(a.id || "");
  });
  return sorted.map((item) => {
    const total = (item.platforms || []).reduce(
      (s, p) => s + (parseFloat(p.amount) || 0),
      0,
    );
    return { ...item, total };
  });
}

export function formatNum(n) {
  const num = parseFloat(n) || 0;
  const parts = num.toFixed(2).split(".");
  const intPart = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  const decPart = parts[1];
  return decPart === "00"
    ? intPart
    : intPart + "." + decPart.replace(/0+$/, "");
}

const weekdays = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"];

export function formatDate(dateStr) {
  if (!dateStr) return "";
  const d = new Date(dateStr);
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  const wd = weekdays[d.getDay()];
  return `${m} · ${day} · ${wd}`;
}

export function saveSelectedIds(ids) {
  uni.setStorageSync(SELECTED_KEY, JSON.stringify(ids || []));
}

export function loadSelectedIds() {
  try {
    const raw = uni.getStorageSync(SELECTED_KEY);
    const parsed = raw && typeof raw === "string" ? JSON.parse(raw) : raw;
    return Array.isArray(parsed) ? parsed : [];
  } catch (e) {
    return [];
  }
}

function buildChange(amount, baseAmount) {
  if (amount === null || baseAmount === null) return null;
  const diff = amount - baseAmount;
  // 差额为 0 时不生成涨跌信息，页面按普通文本显示
  if (diff === 0) return null;
  const pct = baseAmount !== 0 ? (diff / baseAmount) * 100 : 0;
  return { diff, pct };
}

function sortByDateAsc(snapshots) {
  return [...snapshots].sort((a, b) => {
    const dateCmp = a.date.localeCompare(b.date);
    if (dateCmp !== 0) return dateCmp;
    return (a.id || "").localeCompare(b.id || "");
  });
}

function findPreviousSnapshot(allSnapshots, current) {
  const ordered = sortByDateAsc(allSnapshots);
  const idx = ordered.findIndex((item) => item.id === current.id);
  return idx > 0 ? ordered[idx - 1] : null;
}

function getPlatformAmount(snapshot, name) {
  if (!snapshot) return null;
  const platform = (snapshot.platforms || []).find((p) => p.name === name);
  return platform ? parseFloat(platform.amount) || 0 : null;
}

export function buildCompareCards(snapshots, selectedIds) {
  const allSnapshots = withTotals(snapshots);
  const selected = allSnapshots
    .filter((s) => selectedIds.includes(s.id))
    .sort((a, b) => a.date.localeCompare(b.date));
  const names = [];
  selected.forEach((s) => {
    (s.platforms || []).forEach((p) => {
      if (!names.includes(p.name)) names.push(p.name);
    });
  });
  const baseline = selected[0];
  const previousOfBaseline = baseline
    ? findPreviousSnapshot(allSnapshots, baseline)
    : null;
  const cards = selected.map((snapshot, rowIdx) => {
    const isBaseline = rowIdx === 0;
    // 基准卡对比时间上更早的一条快照；其他卡仍相对基准卡
    const compareTarget = isBaseline ? previousOfBaseline : baseline;
    const card = {
      date: snapshot.date,
      id: snapshot.id,
      total: snapshot.total,
      isBaseline,
      changeLabel: isBaseline ? "较上笔" : "较基准",
      totalChange: compareTarget
        ? buildChange(snapshot.total, compareTarget.total)
        : null,
      cells: {},
    };
    names.forEach((name) => {
      const amount = getPlatformAmount(snapshot, name);
      const change =
        compareTarget && amount !== null
          ? buildChange(amount, getPlatformAmount(compareTarget, name))
          : null;
      card.cells[name] = { amount, change };
    });
    return card;
  });
  return { cards, names };
}
