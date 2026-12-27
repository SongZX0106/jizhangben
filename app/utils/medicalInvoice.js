// 金额在识别后立刻转成分。缺失值保留 null，不能把未知的医保金额当成 0。
export function cents(value) {
  const raw = String(value ?? "").trim().replace(/^[¥￥]\s*/, "").replace(/元$/, "");
  if (!/^(?:\d+|\d{1,3}(?:[,，]\d{3})+)(?:\.\d{1,2})?$/.test(raw)) return null;
  const [integer, fraction = ""] = raw.replace(/[,，]/g, "").split(".");
  const result = Number(integer) * 100 + Number(fraction.padEnd(2, "0"));
  return Number.isSafeInteger(result) && result <= 99999999999 ? result : null;
}

export const yuan = value => Number.isSafeInteger(value) ? (value / 100).toFixed(2) : "";
export const breakdown = ["自费", "乙类首自付", "按比例自付", "超限价自费"];
export const amountNames = { total: "医疗总费用", insurance: "医保支付", personal: "个人承担" };

function ticket(value) {
  const id = String(value ?? "").trim();
  return /^[0-9A-Za-z]{4,32}$/.test(id) ? id.toUpperCase() : "";
}

export function invoiceFromFields(fields) {
  const total = cents(fields.total);
  const insurance = cents(fields.insurance);
  const cash = cents(fields.cash);
  const account = cents(fields.account);
  const shared = cents(fields.shared);
  const amounts = [cash, account, shared].filter(x => x != null);
  const personal = cents(fields.personal) ?? (amounts.length ? amounts.reduce((a,b) => a+b, 0) : null);
  const details = {};
  for (const key of breakdown) {
    const value = cents(fields[key]);
    if (value != null) details[key] = value;
  }
  return { code: ticket(fields.code), number: ticket(fields.number), total, insurance, personal, details };
}

export function parseMedicalText(text) {
  const flat = text.replace(/\s/g, "").replace(/[（]/g, "(").replace(/[）]/g, ")");
  const read = pattern => flat.match(new RegExp("(?:" + pattern + ")[:：]?[¥￥]?((?:\\d{1,3}(?:[,，]\\d{3})+|\\d+)(?:\\.\\d{1,2})?)(?![\\d.])"))?.[1];
  return invoiceFromFields({
    code: flat.match(/(?:票据|发票)代码[:：]?([0-9A-Za-z]{4,32})/)?.[1],
    number: flat.match(/(?:票据|发票)号码[:：]?([0-9A-Za-z]{4,32})/)?.[1],
    total: read("\\(小写\\)|小写金额|金额合计(?:\\(元\\))?|合计金额|医疗总费用|费用总额|总费用"),
    insurance: read("医保统筹基金支付|统筹基金支付|医保基金支付|医保支付合计|统筹支付") ?? read("(?:^|[^他])医保支付"),
    personal: read("个人负担合计|个人承担合计|个人支付合计|个人支付总额"),
    cash: read("现金支付|个人现金支付|现金实付"),
    account: read("个人账[户号]支付|医保个账支付|个账支付"),
    shared: read("个人账户共济支付|家庭共济支付"),
    "自费": read("(?:^|[^价全])自费(?:金额)?"),
    "乙类首自付": read("乙类首自付"),
    "按比例自付": read("按比例自付"),
    "超限价自费": read("超限价自费"),
  });
}

export function issue(invoice) {
  if (!invoice || Object.keys(amountNames).some(k => !Number.isSafeInteger(invoice[k]) || invoice[k] < 0)) return "金额不全";
  if (!invoice.total || invoice.total !== invoice.insurance + invoice.personal) return "医保支付与个人承担之和不等于总费用";
  return "";
}

// 只用模型补缺，避免改写已识别的数字。
export function mergeRecognition(local, model) {
  const result = { ...model, details: { ...model.details, ...local.details } };
  for (const key of [...Object.keys(amountNames), "number", "code"]) {
    if (local[key] !== null && local[key] !== "") result[key] = local[key];
  }
  return result;
}

export function summarize(files) {
  const result = { total: 0, insurance: 0, personal: 0, count: 0, pending: 0, reasons: {} };
  const seen = new Set();
  for (const file of files) {
    const inv = file.invoice;
    const id = inv?.number ? (inv.code || "") + "/" + inv.number : "";
    const reason = file.review || issue(inv) || (id && seen.has(id) ? "票据重复" : "");
    if (reason) {
      result.pending++;
      result.reasons[file.id] = reason;
      continue;
    }
    if (id) seen.add(id);
    result.count++;
    for (const key of Object.keys(amountNames)) result[key] += inv[key];
  }
  return result;
}
