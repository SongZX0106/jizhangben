<template>
  <view v-if="record" :class="['medical',{ hasFooter:created }]">
    <template v-if="created">
      <view class="hero">
        <view class="row">
          <view class="hospital">{{ record.hospital }}</view>
          <view class="edit" @click="show('visit')"><uni-icons type="compose" color="#d6e7dd" size="17" /> 编辑就诊</view>
        </view>
        <text class="note">{{ record.date }} · {{ record.kind }}{{ record.note ? ' · ' + record.note : '' }}</text>
        <view class="expense-line">
          <view class="money"><text class="symbol">¥</text>{{ yuan(summary.net) }}</view>
          <text class="caption">个人承担{{ summary.paid ? '（赔付后）' : '' }}</text>
        </view>
        <view class="row totals">
          <view><text>医疗总费用</text><text class="figure">{{ yuan(summary.total) }}</text></view>
          <view><text>医保支付</text><text class="figure">{{ yuan(summary.insurance) }}</text></view>
          <view @click="editor.open(record, true)"><text>商保赔付 ›</text><text class="figure">{{ yuan(summary.paid) }}</text></view>
        </view>
        <text v-if="summary.pending" class="warning">{{ summary.pending }} 张发票待核对或重复，未计入费用</text>
        <text v-if="summary.net < 0" class="warning">赔付高于已计入的个人承担，请核对发票和赔付金额。</text>
      </view>
      <view class="row card progress">
        <view class="progress-label" @click="editor.open(record)">
          <text class="bold">报销进度</text>
          <view :class="['status',{wait:record.status==='已提交',done:record.status==='已报销'}]">
            <view class="dot"></view>{{ record.status }} <uni-icons type="down" size="12" color="currentColor" />
          </view>
        </view>
        <view :class="['quick',{settle:record.status!=='待报销'}]" @click="advance">
          {{ record.status==='待报销' ? '标记已提交' : record.paid!=='' ? '修改赔付' : '登记赔付' }}
        </view>
      </view>
      <view class="row heading">
        <text>报销材料 <text class="sub"> · {{ count }} 份</text></text>
        <text class="link" @click="labelKind = 'category'">＋ 自定义分类</text>
      </view>
      <view class="card materials">
        <MaterialSection v-for="g in sections" :key="g.title" :group="g" :summary="summary" :info-count="infoCount"
          @info="show('info')" @add="add(g,$event)" @remove-group="removeGroup(g)"
          @preview="preview($event,g)" @retake="add(g,'camera',$event)" @remove="remove(g,$event)"
          @move="(i,d) => move(g,i,d)" @invoice="setAmount" @retry="retry" />
      </view>
      <view class="tip"><uni-icons type="info" size="16" color="#8c8375" /> 点相机拍照，点 ＋ 导入。点缩略图看大图，点 ··· 管理原件。</view>
      <view class="footer">
        <view class="footer-content">
          <view>
            <view class="bold">已计入 {{ summary.count }} 张发票</view>
            <text :class="['sub',{danger:summary.pending}]">{{ summary.pending ? summary.pending + ' 张待核对' : '共 ' + count + ' 份原件' }}</text>
          </view>
          <button class="primary pack" @click="show('export')"><uni-icons type="upload" color="white" size="18" /> 打包导出</button>
        </view>
      </view>
      <ClaimEditor ref="editor" @save="updateClaim" />
      <PhotoViewer ref="viewer" />
    </template>

    <view v-if="!created || panel==='visit'" :class="created ? 'veil' : ''" @click.self="closePanel">
      <view :class="created ? 'sheet' : 'card'">
        <view class="row">
          <text class="sheet-title">{{ created ? '编辑就诊' : '新建报销记录' }}</text>
          <view v-if="created" class="close-btn" @click="closePanel"><uni-icons type="closeempty" size="20" color="#625d54" /></view>
        </view>
        <label class="field"><text>医院名称</text><input v-model="visitForm.hospital" placeholder="必填" maxlength="48" /></label>
        <view class="field"><text>就诊日期</text><picker mode="date" :value="visitForm.date" @change="visitForm.date=$event.detail.value">{{ visitForm.date }} ›</picker></view>
        <view class="field"><text>就诊类型</text><picker :range="types" @change="visitForm.kind=types[$event.detail.value]">{{ visitForm.kind }} ›</picker></view>
        <label class="field"><text>备注</text><input v-model="visitForm.note" placeholder="如发烧、复查" /></label>
        <view v-if="!created && db.profiles.length" class="field">
          <text>常用档案</text><picker :range="profileOptions" @change="useProfile(Number($event.detail.value))">{{ chosen }} ›</picker>
        </view>
        <button class="primary" @click="saveVisit">{{ created ? '保存就诊信息' : '创建并添加材料' }}</button>
        <view v-if="created" class="delete-visit" @click="removeVisit">删除本次就诊记录</view>
      </view>
    </view>

    <view v-if="panel==='info' || panel==='export'" class="veil" @click.self="closePanel">
      <view class="sheet">
        <view class="grip"></view>
        <view class="row">
          <text class="sheet-title">{{ panel==='info' ? '基本信息' : '打包导出' }}</text>
          <view class="close-btn" @click="closePanel"><uni-icons type="closeempty" size="20" color="#625d54" /></view>
        </view>
        <ExportPanel v-if="panel==='export'" :record="record" @export="exportFiles" />
        <view v-else>
          <view class="buttons">
            <text v-if="db.profiles.length" class="link" @click="pickProfile">带入常用档案</text>
            <text class="link" @click="visible = !visible">{{ visible ? '隐藏' : '显示' }}敏感信息</text>
          </view>
          <view class="row photo-line">
            <text>基本信息图片 · {{ record.basicFiles.length }} 张</text>
            <view class="buttons">
              <text class="link" @click="add(sections[0],'camera')">拍照</text>
              <text class="link" @click="add(sections[0],'album')">相册</text>
            </view>
          </view>
          <view v-if="record.basicFiles.length" class="info-photos">
            <view v-for="(file,i) in record.basicFiles" :key="file.id" class="info-photo">
              <view class="mini" @click="preview(file,sections[0])"><MaterialThumb :file="file" /></view>
              <text class="remove-photo" @click="remove(sections[0],i)">移除</text>
            </view>
          </view>
          <view v-for="(item,i) in record.info" :key="i" class="field">
            <text>{{ item.label }}</text>
            <input v-model="item.value" :password="!visible && isSensitive(item.label)" maxlength="256" placeholder="选填" @blur="persist()" />
            <text v-if="i >= fields.length" class="link" @click="removeField(i)">移除</text>
          </view>
          <view class="row">
            <text class="link" @click="labelKind = 'field'">＋ 自定义字段</text>
            <text class="link" @click="saveProfile">存为常用档案</text>
          </view>
          <text class="help">常用档案可复用文字、基本信息图片和身份证明。导出时需单独勾选。</text>
          <button class="primary" @click="closePanel">完成</button>
        </view>
      </view>
    </view>
    <LabelDialog v-if="labelKind" :field="labelKind==='field'" :names="usedNames"
      @close="labelKind=''" @save="addLabel" />
    <view v-if="busy" class="mask" @touchmove.stop.prevent><text>{{ busy }}</text></view>
  </view>
</template>
<script setup>
import { ref, computed } from "vue";
import { onLoad, onBackPress } from "@dcloudio/uni-app";
import LabelDialog from "./LabelDialog.vue";
import ExportPanel from "./ExportPanel.vue";
import MaterialSection from "./MaterialSection.vue";
import MaterialThumb from "./MaterialThumb.vue";
import ClaimEditor from "./ClaimEditor.vue";
import PhotoViewer from "./PhotoViewer.vue";
import { toast, confirm, readDb, saveDb, saveProgress, action } from "../../utils/medicalStore.js";
import { yuan } from "../../utils/medicalInvoice.js";
import { recognizeFiles } from "../../utils/medicalRecognition.js";
import { fields, uid, group, newVisit, copy, materialSections, invoiceTitle, applyProfile, profileFiles, expenses, isPdf, allFiles } from "../../utils/medicalRecord.js";

const db = ref(null), record = ref(null), created = ref(false);
const editor = ref(null), viewer = ref(null), visitForm = ref({});
const chosen = ref("不带入"), panel = ref(""), busy = ref(""), visible = ref(false);
const types = ["门诊","住院"];
const labelKind = ref("");
const usedNames = computed(() => [
  ...sections.value.map(g => g.title), ...record.value.info.map(item => item.label), "导出",
]);
const summary = computed(() => expenses([record.value]));
const count = computed(() => allFiles(record.value).length);
const sections = computed(() => materialSections(record.value));
const infoCount = computed(() => record.value.info.filter(x => x.value).length);
const profileOptions = computed(() => [...db.value.profiles.map(p => p.label), "不带入"]);
const isSensitive = label => ["被保险人身份证号","联系电话","家庭住址"].includes(label);

onLoad(query => {
  db.value = readDb();
  if (!db.value) return;
  if (query.id) {
    record.value = db.value.visits.find(v => v.id === query.id);
    if (!record.value) { toast("记录不存在"); return; }
    created.value = true;
  } else {
    record.value = newVisit();
    if (db.value.profiles.length) useProfile(0);
    show("visit");
  }
});
onBackPress(() => {
  if (busy.value) return true;
  if (!created.value) return false;
  if (labelKind.value) { labelKind.value = ""; return true; }
  if (viewer.value?.close() || editor.value?.close()) return true;
  if (panel.value) { closePanel(); return true; }
  return !persist();
});
function show(key) {
  if (key === "visit") {
    const { hospital, note, date, kind } = record.value;
    visitForm.value = { hospital, note, date, kind };
  }
  panel.value = key;
}
function closePanel() {
  if (panel.value === "info" && !persist()) return;
  visible.value = false;
  panel.value = "";
}
function persist(removed = []) {
  const ok = saveDb(db.value, removed);
  if (ok) uni.setStorageSync("medical_last_year", record.value.date.slice(0,4));
  return ok;
}
function saveVisit() {
  const form = visitForm.value;
  form.hospital = form.hospital.trim();
  if (!form.hospital) return toast("请填写医院名称");
  const previous = { ...record.value };
  Object.assign(record.value,form);
  if (!created.value) db.value.visits.unshift(record.value);
  if (!persist()) {
    Object.assign(record.value,previous);
    if (!created.value) db.value.visits.shift();
    return;
  }
  created.value = true;
  closePanel();
  toast("已保存");
}
function advance() {
  const v = record.value;
  if (v.status === "待报销" && !v.paid) updateClaim(v.id, { status:"已提交", paid:"" });
  else editor.value.open(v,true);
}
function updateClaim(id, values) {
  if (!saveProgress(db.value,id,values)) return;
  editor.value.close();
  toast("已更新为「" + values.status + "」");
}
function useProfile(i) {
  const profile = db.value.profiles[i];
  chosen.value = profile?.label || "不带入";
  applyProfile(record.value, profile || { info: newVisit().info, files: [] });
}
function pickProfile() {
  uni.showActionSheet({ itemList: db.value.profiles.map(p => p.label), success: async res => {
    if (!await confirm("带入档案？","将替换本次的文字、基本信息图片和身份证明原件。")) return;
    const old = [...record.value.basicFiles, ...(group(record.value,"身份证明")?.files || [])];
    useProfile(res.tapIndex);
    persist(old);
  } });
}
async function saveProfile() {
  const label = record.value.info[0].value.trim();
  if (!label) return toast("请先填写被保险人姓名");
  const profiles = db.value.profiles;
  const i = profiles.findIndex(p => p.label === label);
  if (i >= 0 && !await confirm("更新同名档案？","将替换常用文字、基本信息图片和身份证明，不影响其他历史就诊记录。")) return;
  const profile = { id: uid(), label, info: copy(record.value.info), basicFiles: copy(record.value.basicFiles), files: copy(group(record.value,"身份证明")?.files || []) };
  const old = i >= 0 ? profiles.splice(i,1,profile)[0] : null;
  if (!old) profiles.push(profile);
  if (persist(old ? profileFiles(old) : [])) toast("已保存常用档案");
}
function addLabel(name) {
  if (!labelKind.value) return;
  const field = labelKind.value === "field";
  const items = field ? record.value.info : record.value.groups;
  items.push(field ? { label: name, value: "" } : { title: name, files: [] });
  if (!persist()) {
    items.pop();
    return;
  }
  labelKind.value = "";
}
async function removeField(i) {
  if (await confirm("移除字段？","会同时移除本次填写的内容。")) { record.value.info.splice(i,1); persist(); }
}
function removeGroup(g) {
  record.value.groups.splice(record.value.groups.indexOf(g),1);
  persist();
}
async function run(title, task) {
  if (busy.value || !persist()) return;
  busy.value = title;
  try { await task(); } catch(e) { toast(e.message || "操作失败，请重试"); }
  finally { busy.value = ""; }
}
async function recognize(files) {
  await recognizeFiles(files, db.value.cloud, message => busy.value = message);
  if (!persist()) return;
  if (summary.value.pending) toast("存在未计入汇总的发票，请核对");
}
function add(g, source, index = null) {
  run("正在添加原件…", async () => {
    // 已安装的安卓基座用“医疗发票”选择票据取景框。
    const label = g.title === invoiceTitle ? "医疗发票" : g.title;
    const { files } = await action(source === "camera" ? "camera" : "pick", { label, pdf: source === "pdf" });
    if (!files?.length) return;
    if (index != null && !await confirm("确认替换原件？","将用本次拍摄的 " + files.length + " 张照片替换选中的一份原件。","替换")) {
      await action("delete", { names: files.map(f => f.name) });
      return;
    }
    files.forEach(f => f.id = uid());
    const removed = index == null ? [] : g.files.splice(index, 1, ...files);
    if (index == null) g.files.push(...files);
    if (!persist(removed)) return;
    if (g.title === invoiceTitle) await recognize(g.files.filter(f => files.some(n => n.id === f.id)));
  });
}
async function retry(file) {
  if (file.invoice && !await confirm("重新识别？","成功后会替换当前金额和明细。")) return;
  run("准备识别…", () => recognize([file]));
}
function setAmount(file, invoice) {
  Object.assign(file, { invoice, review: "", message: "" });
  persist();
}
function preview(file,g) {
  if (isPdf(file)) return run("打开 PDF…", () => action("preview",{name:file.name}));
  viewer.value.open(file,g);
}
function move(g,i,offset) {
  g.files.splice(i+offset,0,...g.files.splice(i,1));
  persist();
}
async function remove(g,i) {
  if (!await confirm("删除这份材料？","将移除本次记录中的原件，相关金额会重新汇总。","删除")) return;
  persist(g.files.splice(i,1));
}
async function removeVisit() {
  if (!await confirm("删除本次就诊？","本次所有信息和未被其他记录引用的材料将被永久删除。","删除")) return;
  const index = db.value.visits.findIndex(v => v.id === record.value.id);
  db.value.visits.splice(index,1);
  if (!saveDb(db.value,allFiles(record.value))) { db.value.visits.splice(index,0,record.value); return; }
  created.value = false;
  uni.navigateBack();
}
function exportFiles(op, plan) {
  run("正在打包原件…", async () => {
    const result = await action(op,plan);
    if (result.saved) { closePanel(); toast("已保存 ZIP"); }
  });
}
</script>
<style scoped>
@import "./medical.css";
.hasFooter { padding-bottom: calc(110px + env(safe-area-inset-bottom)); }
.edit { display: flex; gap: 5px; align-items: center; color: #d6e7dd; padding: 4px 0; flex-shrink: 0; }
.hospital { font-size: 19px; font-weight: 700; }
.note { display: block; font-size: 13px; color: #d0e3d9; margin-top: 4px; }
.hero { margin-bottom: 0; padding: 15px 18px; border-radius: 19px 19px 0 0; }
.expense-line { margin-top: 12px; display: flex; align-items: baseline; flex-wrap: wrap; column-gap: 10px; }
.expense-line .money { font-size: 30px; }
.expense-line .caption { margin: 0; font-size: 12px; }
.totals { margin-top: 11px; padding-top: 11px; }
.progress { padding: 11px 14px; flex-wrap: wrap; border-radius: 0 0 19px 19px; border-top: none; }
.heading { margin: 14px 2px 9px; }
.progress-label { display: flex; gap: 10px; align-items: center; }
.materials { padding: 0 15px; }
.tip { color: #756e65; line-height: 1.8; font-size: 12px; padding: 0 5px; }
.footer { position: fixed; bottom: 0; left: 0; right: 0; z-index: 10; background: #fffefa; box-shadow: 0 -5px 25px #3f38200a; border-top: 1px solid #eee9df; }
.footer-content { display: flex; justify-content: space-between; align-items: center; gap: 14px; padding: 12px 18px calc(12px + env(safe-area-inset-bottom)); max-width: 605px; margin: auto; }
.footer-content .bold { font-size: 14px; margin-bottom: 2px; }
.pack { display: flex; align-items: center; justify-content: center; gap: 7px; margin: 0; width: 46%; }
.photo-line { border-radius: 12px; padding: 5px 12px; margin: 5px 0 10px; background: #f6f3ec; font-size: 14px; }
.info-photos { display: flex; gap: 10px; flex-wrap: wrap; }
.info-photo { width: 76px; text-align: center; }
.mini { height: 82px; }
.remove-photo { display: block; line-height: 32px; font-size: 12px; color: #a4482d; }
.delete-visit { color: #a14d37; padding: 8px 0; font-size: 14px; text-align: center; }
.mask { position: fixed; left: 0; right: 0; top: 0; bottom: 0; z-index: 100; display: flex; align-items: center; justify-content: center; background: #24191345; }
.mask text { background: #2b251f; color: white; padding: 20px; border-radius: 12px; }
@media (max-width: 370px) {
  .progress { padding: 12px 10px; gap: 4px; }
  .progress-label { gap: 5px; font-size: 14px; }
  .quick { padding: 0 8px; font-size: 13px; }
  .status { padding: 7px; }
}
</style>
