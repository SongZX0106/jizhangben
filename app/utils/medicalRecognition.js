import { getSettings, isConfigured } from "./recognitionSettings.js";
import { createRecognizer } from "./amountRecognition.js";
import { issue, parseMedicalText } from "./medicalInvoice.js";
import { action } from "./medicalStore.js";
import { isPdf } from "./medicalRecord.js";

export async function recognizeFiles(files, cloud, progress) {
  const settings = getSettings();
  const engine = cloud && isConfigured(settings) ? createRecognizer(settings) : null;
  for (const [i, file] of files.entries()) {
    progress("识别发票 " + (i + 1) + "/" + files.length);
    const payload = { name: file.name };
    let invoice = null;
    let message = "";
    try {
      if (isPdf(file)) {
        const result = await action("pdf", payload).catch(() => null);
        if (result && result.pages !== 1) {
          file.review = "多页 PDF 请手动核对总额";
          continue;
        }
        if (result?.text) invoice = parseMedicalText(result.text);
      }
      if (issue(invoice)) {
        if (!engine) {
          message = cloud ? "请先配置金额识别密钥，或手动填写" : "云识别未开启，可手动填写或在助手首页开启后重试";
        } else {
          const { base64 } = await action("image", payload);
          const recognized = await engine.recognizeInvoice(base64);
          invoice = { ...recognized, code: recognized.code || invoice?.code || "", number: recognized.number || invoice?.number || "" };
        }
      }
    } catch (error) { message = error.message || "识别失败"; }
    if (!issue(file.invoice) && issue(invoice)) {
      file.message = "重试未成功，保留上次金额。" + message;
      continue;
    }
    file.invoice = invoice;
    file.message = message;
    file.review = !issue(invoice) && !invoice.number ? "缺少票据号码，请确认未重复" : "";
  }
}
