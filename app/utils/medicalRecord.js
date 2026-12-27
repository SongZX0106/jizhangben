import { amountNames, cents, summarize, yuan } from "./medicalInvoice.js";

export const invoiceTitle = "发票";
export const categories = ["门诊材料", "病历信息", invoiceTitle];
const defaultGroups = () => categories.map(title => ({ title, files: [] }));
export const fields = ["被保险人姓名", "被保险人身份证号", "监护人姓名", "联系电话", "家庭住址", "开户人姓名", "开户银行", "银行卡号"];
export const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2);
export const copy = obj => JSON.parse(JSON.stringify(obj));
export const pad = x => String(x).padStart(2, "0");
export const isPdf = file => file.name.endsWith(".pdf");
export const group = (record, key) => record.groups.find(item => item.title === key);
export const invoices = record => group(record, invoiceTitle).files;
export const statuses = ["待报销", "已提交", "已报销"];
export const basicGroup = record => ({ title: "基本信息", files: record.basicFiles || [] });
export const materialSections = record => [basicGroup(record), ...record.groups];
export const allFiles = record => [...(record.basicFiles || []), ...record.groups.flatMap(g => g.files)];
export const profileFiles = profile => [...(profile.files || []), ...(profile.basicFiles || [])];

// 只迁移旧版预设，保留已有原件和自建分类。新版自建的同名分类不再参与迁移。
const legacyOptional = ["检查检验报告", "费用清单", "处方单", "身份证明", "其他材料"];
export function upgradeVisit(record) {
  if (record.categoryVersion >= 2) return;
  const groups = defaultGroups();
  for (const old of record.groups) {
    const title = old.title === "医疗发票" ? invoiceTitle : old.title === "病历材料" ? "病历信息" : old.title;
    const target = groups.find(g => g.title === title);
    if (target) target.files.push(...old.files);
    else if (old.files.length || !legacyOptional.includes(title)) groups.push(old);
  }
  record.groups = groups;
  record.basicFiles = record.basicFiles || [];
  record.categoryVersion = 2;
}

// 发票保持原始结算金额，商保赔付只在就诊及年度统计中扣一次。
export function expenses(visits) {
  const result = summarize(visits.flatMap(invoices));
  const paid = visits.reduce((sum,v) => sum + (cents(v.paid) ?? 0), 0);
  return { ...result, paid, net: result.personal - paid };
}

export function claimUpdate(status, input) {
  if (!statuses.includes(status)) throw new Error("请选择报销进度");
  const raw = String(input ?? "").trim();
  if (status !== "已报销" || !raw) return { status, paid: "" };
  const value = cents(raw);
  if (value == null) throw new Error("请输入有效金额，最多保留两位小数");
  return { status, paid: yuan(value) };
}

export function newVisit() {
  const date = new Date();
  return {
    id: uid(), date: [date.getFullYear(), pad(date.getMonth()+1), pad(date.getDate())].join("-"),
    hospital: "", kind: "门诊", note: "", paid: "", status: "待报销",
    basicFiles: [], info: fields.map(label => ({ label, value: "" })),
    categoryVersion: 2, groups: defaultGroups(),
  };
}

export function applyProfile(record, profile) {
  record.info = copy(profile.info);
  record.basicFiles = copy(profile.basicFiles || []);
  const identity = group(record, "身份证明");
  if (identity) identity.files = copy(profile.files || []);
  else if (profile.files?.length) record.groups.push({ title: "身份证明", files: copy(profile.files) });
}

export function unreferenced(db, removed) {
  const used = new Set([...db.visits.flatMap(allFiles), ...db.profiles.flatMap(profileFiles)].map(f => f.name));
  return [...new Set(removed.map(f => f.name))].filter(name => !used.has(name));
}

function safe(text) {
  return text.replace(/[\\/:*?"<>|\u0000-\u001f]/g, "_").replace(/^\.+|\.+$/g, "").trim().slice(0, 40) || "材料";
}

export function archivePlan(record, selectedGroups, selectedFields) {
  const entries = [];
  const totals = summarize(invoices(record));
  const prefix = record.date + "_" + safe(record.hospital) + "_" + record.kind;
  const lines = ["医疗费用汇总", "就诊日期：" + record.date, "医院：" + record.hospital, "就诊类型：" + record.kind];
  if (selectedGroups.includes(invoiceTitle)) {
    const files = invoices(record);
    lines.push("计入汇总：" + totals.count + " 张，待核对或重复：" + totals.pending + " 张");
    for (const key of Object.keys(amountNames)) lines.push(amountNames[key] + "：" + yuan(totals[key]) + " 元");
    files.forEach((f, i) => {
      const reason = totals.reasons[f.id];
      lines.push("", "发票 " + pad(i + 1) + (reason ? "（未计入 · " + reason + "）" : ""));
      if (reason) return;
      for (const key of Object.keys(amountNames)) lines.push(amountNames[key] + "：" + yuan(f.invoice[key]) + " 元");
      for (const [label, value] of Object.entries(f.invoice.details || {})) lines.push(label + "：" + yuan(value) + " 元");
    });
    lines.push("", "金额按所选票据整理，待核对和重复票据未计入。");
    entries.push({ path: "00_费用汇总.txt", text: lines.join("\r\n") });
  }
  const info = record.info.filter((item, i) => item.value && selectedFields.includes(i));
  if (info.length) entries.push({ path: "01_基本信息/基本信息.txt", text: info.map(i => i.label + "：" + i.value).join("\r\n") });
  if (selectedGroups.includes("基本信息")) {
    basicGroup(record).files.forEach((file, i) => {
      entries.push({ name: file.name, path: "01_基本信息/图片_" + pad(i + 1) + "." + file.name.split(".").pop() });
    });
  }
  record.groups.forEach(({ title, files }, i) => {
    if (!selectedGroups.includes(title)) return;
    files.forEach((f, j) => {
      const label = safe(title);
      const amount = f.invoice?.total != null && !totals.reasons[f.id] ? "_" + yuan(f.invoice.total) + "元" : "";
      const path = pad(i + 2) + "_" + label + "/" + label + "_" + pad(j + 1) + amount + "." + f.name.split(".").pop();
      entries.push({ path, name: f.name });
    });
  });
  return { title: prefix + "报销材料.zip", entries };
}
