<template>
  <view>
    <text v-if="reason" class="help danger">{{ reason }} · 未计入汇总</text>
    <text v-if="file.message" class="help">{{ file.message }}</text>
    <view class="buttons bill-links">
      <text class="link" @click="edit">{{ form ? '取消修改' : '核对金额' }}</text>
      <text v-if="!form" class="link" @click="$emit('retry')">重新识别</text>
    </view>
    <view v-if="form">
      <label class="field"><text>票据代码</text><input v-model="form.code" placeholder="可选" maxlength="32" /></label>
      <label class="field"><text>票据号码</text><input v-model="form.number" placeholder="用于查重" maxlength="32" /></label>
      <label v-for="(label,key) in amountNames" :key="key" class="field">
        <text>{{ label }}</text><input v-model="form[key]" type="digit" placeholder="元" />
      </label>
      <text class="help">个人承担包含现金及个人账户支付。请勿只填票面「自费」一栏。</text>
      <view v-for="(value,key) in form.details" :key="key" class="field">
        <text>{{ key }}</text><input v-model="form.details[key]" type="digit" placeholder="可选明细" />
      </view>
      <button class="secondary" @click="save">确认金额</button>
    </view>
  </view>
</template>
<script setup>
import { ref } from "vue";
import { amountNames, yuan, cents, issue, invoiceFromFields } from "../../utils/medicalInvoice.js";
import { toast } from "../../utils/medicalStore.js";
const props = defineProps({ file: Object, reason: String });
const emit = defineEmits(["update","retry"]);
const form = ref(null);
function edit() {
  if (form.value) { form.value = null; return; }
  const inv = props.file.invoice || {};
  const data = { code: inv.code || "", number: inv.number || "", details: {} };
  for (const key of Object.keys(amountNames)) data[key] = yuan(inv[key]);
  for (const [k,v] of Object.entries(inv.details || {})) data.details[k] = yuan(v);
  form.value = data;
}
function save() {
  const data = form.value;
  const inv = invoiceFromFields({ ...data, ...data.details });
  if ((data.code && !inv.code) || (data.number && !inv.number)) return toast("票据代码和号码须为 4 至 32 位数字或字母");
  if (Object.values(data.details).some(v => v && cents(v) == null)) return toast("请核对个人支付明细");
  if (issue(inv)) return toast(issue(inv));
  emit("update", inv);
  form.value = null;
}
</script>
<style scoped>
@import "./medical.css";
.bill-links { gap: 18px; margin-top: 5px; }
.bill-links .link { font-size: 13px; }
.bill-links .link + .link { color: #736859; }
</style>
