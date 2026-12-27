import test from "node:test";
import assert from "node:assert/strict";
import { cents, yuan, parseMedicalText, invoiceFromFields, issue, summarize, mergeRecognition } from "../app/utils/medicalInvoice.js";
import { expenses, claimUpdate, allFiles, profileFiles, basicGroup, newVisit, group, invoices, unreferenced, applyProfile, archivePlan, materialSections, upgradeVisit } from "../app/utils/medicalRecord.js";
import { createRecognizer, parseBalance } from "../app/utils/amountRecognition.js";

// 仅保留有代表性的字段和金额，使用虚构编号。
const sample = [
  "票据代码：00001234 票据号码:00123456",
  "金额合计（大写）玖佰元肆角（小写）900.40",
  "补缴金额:510.44 起付标准:300 自费:17.04 乙类首自付：16.83",
  "按比例自付:467.12 现金支付:510.44 个人账户支付:0",
  "医保统筹基金支付：389.96 超限价自费:9.45 个人账户共济支付:0",
].join("\n");
const invoice = parseMedicalText(sample);
test("住院票据保留前导零，补缴金额和自费明细不重复相加", () => {
  assert.deepEqual(invoice, {
    code:"00001234", number:"00123456", total:90040, insurance:38996, personal:51044,
    details: { 自费:1704, 乙类首自付:1683, 按比例自付:46712, 超限价自费:945 },
  });
  assert.equal(issue(invoice), "");
});
test("门诊含个人账户、共济和现金支付", () => {
  const v = parseMedicalText("总费用￥1,000.00 医保支付:600 个人账户支付 123.01 现金支付：200.99 家庭共济支付：76");
  assert.equal(v.personal, 40000);
  assert.equal(issue(v), "");
  assert.equal(cents("0.1") + cents("0.20"), 30);
  assert.equal(yuan(30), "0.30");
  for (const invalid of ["", null, "-1", "1e5", "1.231", "1,00", "NaN"]) assert.equal(cents(invalid), null);
});
test("未知医保支付不默认为零，票面自费不代替个人承担", () => {
  assert.equal(issue(parseMedicalText("合计金额100 自费100")), "金额不全");
  assert.equal(issue(invoiceFromFields({ total:100, insurance:0, personal:100 })), "");
  assert.ok(issue(invoiceFromFields({ total:101, insurance:0, personal:100 })));
});
test("重复、待核对和不平衡记录不计入，多张票据按分求和，删除和修改后重算", () => {
  const files = [
    {id:"a",invoice}, {id:"b",invoice}, {id:"c",review:"多页",invoice},
    {id:"d",invoice:{...invoice, total:1}}, {id:"e",invoice:invoiceFromFields({ total:120, insurance:60, personal:60 })},
  ];
  const t = summarize(files);
  assert.deepEqual([t.count,t.pending,t.total,t.insurance,t.personal], [2,3,102040,44996,57044]);
  assert.equal(t.reasons.b, "票据重复");
  files.shift();
  assert.equal(summarize(files).count, 2);
  files[0].invoice = { ...invoice, total:90041 };
  assert.equal(summarize(files).personal, 6000);
});
test("导出按分类和顺序命名，过滤敏感信息和未选中原件，汇总注明未计入原因", () => {
  const r = newVisit();
  r.hospital = "A/医院";
  r.info[0].value = "示例姓名";
  r.info[7].value = "测试卡号";
  r.groups.push({title:"身份证明",files:[{name:"private.jpg"}]});
  invoices(r).push({id:"1", name:"demo.pdf", invoice}, {id:"2",name:"other.jpg",invoice});
  const plan = archivePlan(r,["发票"],[0]);
  assert.equal(plan.entries.length,4);
  assert.equal(plan.title.includes("/"),false);
  assert.equal(plan.entries[2].path, "04_发票/发票_01_900.40元.pdf");
  assert.match(plan.entries[0].text,/医疗总费用：900.40 元/);
  assert.match(plan.entries[0].text,/票据重复/);
  assert.match(plan.entries[1].text,/示例姓名/);
  assert.doesNotMatch(JSON.stringify(plan),/private|测试卡号/);
  assert.deepEqual(archivePlan(r,[],[]).entries,[]);
});
test("复用档案不会改写历史记录，仅最后一个引用删除时清理原件", () => {
  const files = [{name:"id.jpg"}];
  const profile = {info:[{label:"姓名",value:"甲"}],files};
  const r = newVisit();
  applyProfile(r,profile);
  profile.info[0].value = "乙";
  assert.equal(r.info[0].value,"甲");
  assert.deepEqual(unreferenced({visits:[r],profiles:[]},files),[]);
  assert.deepEqual(unreferenced({visits:[],profiles:[profile]},files),[]);
  assert.deepEqual(unreferenced({visits:[],profiles:[]},files),["id.jpg"]);
});
test("原资产余额解析行为保留", () => {
  assert.deepEqual(parseBalance('{"name":"示例银行","balance":"1,210.20"}'),{name:"示例银行",balance:1210.2});
  assert.throws(() => parseBalance('{"balance":null}'));
});
test("模拟云端 OCR，结构清楚时不请求百炼，补充缺项时优先本地数字", async () => {
  let count = 0;
  let words = sample;
  const settings = { baiduApiKey:"mock", baiduSecretKey:"mock", dashscopeApiKey:"mock" };
  globalThis.uni = { request(opts) {
    count++;
    const data = opts.url.includes("oauth") ? {access_token:"mock"} : opts.url.includes("baidu")
      ? {words_result:[{words}]} : {choices:[{message:{content:'{"insurance":389.96,"total":1}'}}]};
    opts.success({statusCode:200,data});
    opts.complete();
  }};
  try {
    const engine = createRecognizer(settings);
    assert.deepEqual(await engine.recognizeInvoice("mock"),invoice);
    assert.equal(count,2);
    words = sample.replace("医保统筹基金支付：389.96","");
    assert.deepEqual(await engine.recognizeInvoice("mock"),invoice);
    assert.equal(count,4);
    assert.equal(mergeRecognition(invoice,{total:1}).total,90040);
  } finally { delete globalThis.uni; }
});
test("登记赔付和修改进度后按分重算，不改写原票，年度费用去重", () => {
  const r = newVisit();
  invoices(r).push({id:"a",name:"a.pdf",invoice});
  Object.assign(r,claimUpdate("已提交",""));
  assert.equal(expenses([r]).net,51044);
  Object.assign(r,claimUpdate("已报销","400"));
  assert.equal(r.paid,"400.00");
  assert.equal(expenses([r]).net,11044);
  assert.equal(expenses([r]).personal,51044);
  const other = newVisit();
  invoices(other).push({id:"b",name:"b.jpg",invoice}, {id:"c",name:"c.jpg",
    invoice:invoiceFromFields({ total:"100.03",insurance:"10.01",personal:"90.02",number:"77777" })});
  Object.assign(other,claimUpdate("已报销","90.01"));
  const total = expenses([r,other]);
  assert.deepEqual([total.net,total.paid,total.count,total.pending],[11045,49001,2,1]);
  assert.equal(expenses([r]).net,11044);
  Object.assign(r,claimUpdate("已报销","0"));
  assert.equal(expenses([r]).net,51044);
  Object.assign(r,claimUpdate("已提交","400"));
  assert.equal(r.paid,"");
  assert.throws(()=>claimUpdate("已报销","-1"));
  assert.throws(()=>claimUpdate("已报销","12.345"));
  assert.throws(()=>claimUpdate("未知","5"));
});

test("基本信息图片独立勾选、复用和清理，旧档案无图片也能使用", () => {
  const r = newVisit();
  delete r.basicFiles;
  const profile = {info:r.info, files:[{name:"id.jpg"}]};
  assert.deepEqual(basicGroup(r).files, []);
  applyProfile(r, profile);
  assert.deepEqual(r.basicFiles, []);
  profile.basicFiles = [{name:"card.png"},{name:"proof.jpg"}];
  applyProfile(r,profile);
  r.info[0].value = "甲";
  assert.equal(allFiles(r).length,3);
  const text = archivePlan(r,[],[0]).entries;
  assert.equal(text.length,1);
  assert.equal(text[0].name,undefined);
  const photos = archivePlan(r,["基本信息"],[]).entries;
  assert.deepEqual(photos.map(f=>f.path),["01_基本信息/图片_01.png","01_基本信息/图片_02.jpg"]);
  assert.deepEqual(photos.map(f=>f.name),["card.png","proof.jpg"]);
  const removed = r.basicFiles.splice(0,1);
  assert.equal(profile.basicFiles.length,2);
  assert.deepEqual(unreferenced({visits:[r],profiles:[profile]}, removed),[]);
  assert.deepEqual(unreferenced({visits:[r],profiles:[]},profileFiles(profile)),["card.png"]);
});

const titles = record => materialSections(record).map(g => g.title);
const defaults = ["基本信息","门诊材料","病历信息","发票"];
test("默认四类按指定顺序排列，自建分类追加、导出并在重载后保留", () => {
  const r = newVisit();
  applyProfile(r,{info:r.info,files:[]});
  assert.deepEqual(titles(r),defaults);
  r.groups.push({title:"处方单",files:[]});
  const saved = JSON.parse(JSON.stringify(r));
  upgradeVisit(saved);
  assert.deepEqual(titles(saved),[...defaults,"处方单"]);
  materialSections(saved).forEach((g,i) => g.files.push({id:String(i), name:i+".jpg"}));
  const files = archivePlan(saved,titles(saved),[]).entries.filter(e=>e.name);
  assert.deepEqual(files.map(e => e.path.split("/")[0]),["01_基本信息","02_门诊材料","03_病历信息","04_发票","05_处方单"]);
});

test("旧记录保留已有材料和自建分类，合并同名分类后仍能汇总发票", () => {
  const old = {groups:[
    {title:"病历材料",files:[{name:"a.jpg"}]},
    {title:"检查检验报告",files:[]},
    {title:"医疗发票",files:[{id:"b",name:"b.pdf",invoice}]},
    {title:"费用清单",files:[{name:"c.pdf"}]},
    {title:"处方单",files:[]},
    {title:"身份证明",files:[]},
    {title:"其他材料",files:[]},
    {title:"病历信息",files:[{name:"d.jpg"}]},
    {title:"自定义",files:[]},
  ]};
  upgradeVisit(old);
  upgradeVisit(old);
  assert.deepEqual(titles(old),[...defaults,"费用清单","自定义"]);
  assert.deepEqual(group(old,"病历信息").files.map(f=>f.name),["a.jpg","d.jpg"]);
  assert.equal(allFiles(old).length,4);
  assert.equal(expenses([old]).personal,51044);
});
