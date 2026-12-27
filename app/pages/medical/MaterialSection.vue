<template>
  <view class="section">
    <view class="row">
      <view class="label" @click="basic ? $emit('info') : choose()">
        <view :class="['stamp',icon[1]]"><uni-icons :type="icon[0]" size="20" :color="icon[2]" /></view>
        <view>
          <view class="title">{{ group.title }} <text v-if="!basic && group.files.length" class="count">{{ group.files.length }}</text></view>
          <text v-if="basic" class="detail">{{ infoCount }} 项 · {{ group.files.length }} 张图</text>
          <text v-else-if="bill && summary.pending" class="detail red">{{ summary.pending }} 张待核对</text>
        </view>
      </view>
      <view class="actions">
        <text v-if="basic" class="link" @click="$emit('info')">编辑</text>
        <view v-if="custom && !group.files.length" class="icon-btn" aria-label="移除空分类" @click="$emit('removeGroup')"><uni-icons type="trash" size="18" color="#978478" /></view>
        <view class="icon-btn" :aria-label="'拍摄'+group.title" @click="$emit('add','camera')"><uni-icons type="camera" size="23" color="#346354" /></view>
        <view class="icon-btn plus" :aria-label="'添加'+group.title" @click="choose"><uni-icons type="plusempty" size="19" color="#386956" /></view>
      </view>
    </view>
    <template v-if="bill">
      <text v-if="!group.files.length" class="help">每张发票单独拍摄，或点 ＋ 导入电子发票。</text>
      <view v-for="(file,i) in group.files" :key="file.id" class="invoice">
        <view class="row">
          <view class="bill-preview" @click="$emit('preview', file)">
            <view class="bill-image"><MaterialThumb :file="file" /></view>
            <view class="bill-text">
              <text class="bill-number">发票 {{ pad(i+1) }}</text>
              <view class="amount">{{ file.invoice?.total != null ? '¥ ' + yuan(file.invoice.total) : '待填写金额' }}</view>
              <text v-if="file.invoice" class="detail">医保 {{ yuan(file.invoice.insurance) || '—' }} · 票面个人 {{ yuan(file.invoice.personal) || '—' }}</text>
              <text v-else class="detail">点按预览原件</text>
            </view>
          </view>
          <view class="icon-btn" aria-label="管理发票" @click="options(file,i)"><uni-icons type="more-filled" size="20" color="#736b5f" /></view>
        </view>
        <InvoiceEditor :file="file" :reason="summary.reasons[file.id]" @retry="$emit('retry',file)" @update="$emit('invoice',file,$event)" />
      </view>
    </template>
    <view v-else-if="group.files.length" class="grid">
      <view v-for="(file,i) in group.files" :key="file.id" class="tile">
        <view class="preview" :aria-label="'预览'+group.title+(i+1)" @click="$emit('preview',file)">
          <MaterialThumb :file="file" />
        </view>
        <view class="tile-footer" @click="options(file,i)">
          <text>{{ pad(i+1) }}</text><uni-icons type="more-filled" color="#776f67" size="17" />
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import { categories, invoiceTitle, isPdf, pad } from "../../utils/medicalRecord.js";
import { yuan } from "../../utils/medicalInvoice.js";
import MaterialThumb from "./MaterialThumb.vue";
import InvoiceEditor from "./InvoiceEditor.vue";
const props = defineProps({ group: Object, infoCount: Number, summary: Object });
const emit = defineEmits(["info","add","removeGroup","preview","retry","invoice","move","remove","retake"]);
const basic = computed(() => props.group.title === "基本信息");
const bill = computed(() => props.group.title === invoiceTitle);
const custom = computed(() => !basic.value && !categories.includes(props.group.title));
const icons = new Map([
  ["基本信息", ["person","sage","#376955"]],
  ["门诊材料", ["folder-add","sand","#946b30"]],
  ["病历信息", ["compose","blue","#506e90"]],
  [invoiceTitle, ["wallet","peach","#ac5337"]],
  ["检查检验报告", ["scan","sage","#376955"]],
  ["费用清单", ["list","sand","#946b30"]],
  ["处方单", ["medal","blue","#506e90"]],
  ["身份证明", ["auth","peach","#ac5337"]],
]);
const icon = computed(() => icons.get(props.group.title) || ["paperclip","gray","#766e62"]);
function choose() {
  const itemList = ["连续拍照","从相册选择原图"];
  if (!basic.value) itemList.push("导入 PDF");
  uni.showActionSheet({ title: "添加" + (basic.value ? "基本信息图片" : props.group.title), itemList,
    success: ({tapIndex}) => emit("add", ["camera","album","pdf"][tapIndex]) });
}
function options(file,i) {
  const list = [["预览原件", () => emit("preview",file)]];
  if (i > 0) list.push(["向前移", () => emit("move",i,-1)]);
  if (i+1 < props.group.files.length) list.push(["向后移", () => emit("move",i,1)]);
  if (!isPdf(file)) list.push(["重拍替换", () => emit("retake",i)]);
  list.push(["删除原件", () => emit("remove",i)]);
  uni.showActionSheet({ itemList: list.map(a=>a[0]), success: ({tapIndex}) => list[tapIndex][1]() });
}
</script>
<style scoped>
@import "./medical.css";
.section { padding: 12px 0; }
.section + .section { border-top: 1px solid #efebe4; }
.label, .actions, .stamp, .icon-btn, .bill-preview, .tile-footer { display: flex; align-items: center; }
.label { gap: 11px; flex: 1; min-width: 0; }
.stamp,.icon-btn { width: 36px; height: 36px; flex-shrink: 0; border-radius: 11px; justify-content: center; }
.stamp { width: 38px; height: 38px; }
.sage { background: #e5efe7; }
.peach { background: #f9eade; }
.blue { background: #e9eef6; }
.gray { background: #efece7; }
.sand { background: #f8efd9; }
.title { font-size: 15px; font-weight: 650; line-height: 22px; }
.count { font-size: 12px; color: #857b70; margin-left: 3px; }
.detail,.bill-number { font-size: 12px; color: #786f65; line-height: 18px; }
.red { color: #ab482b; }
.actions { gap: 5px; flex-shrink: 0; }
.plus { background: #edf3ed; }
.grid { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 10px; margin: 12px 0 -2px; }
.tile { overflow: hidden; border: 1px solid #ece7df; border-radius: 12px; background: #fbf9f4; }
.preview { height: clamp(88px,27vw,146px); }
.tile-footer { justify-content: space-between; padding: 0 9px; height: 31px; color: #796e61; font-size: 12px; }
.invoice { margin-top: 13px; border-radius: 14px; background: #f8f6f1; padding: 12px 10px 3px 12px; }
.bill-preview { flex: 1; min-width: 0; gap: 12px; }
.bill-image { flex: 0 0 64px; height: 74px; }
.bill-text { min-width: 0; }
.amount { font-size: 18px; font-weight: 650; padding: 3px 0; }
@media (max-width: 370px) {
  .actions { gap: 1px; }
  .stamp { width: 32px; height: 34px; }
  .label { gap: 7px; }
  .bill-image { flex-basis: 49px; }
  .preview { height: 92px; }
}
</style>
