<template>
  <view class="veil name-mask" @click.self="emit('close')" @touchmove.stop.prevent>
    <view class="dialog" role="dialog" :aria-label="'自定义' + label" @click.stop>
      <view class="row">
        <view class="title">
          <view class="stamp">
            <uni-icons :type="field ? 'compose' : 'folder-add'" color="#2d6554" size="22" />
          </view>
          <text class="sheet-title">自定义{{ label }}</text>
        </view>
        <view class="close-btn" aria-label="关闭" @click="emit('close')">
          <uni-icons type="closeempty" size="19" color="#625d54" />
        </view>
      </view>
      <text class="help">{{ field ? '添加到基本信息，稍后可填写内容。' : '新分类将排在本次报销材料的末尾。' }}</text>
      <view :class="['name-input', { invalid: error }]">
        <input v-model="draft" type="text" :focus="true" :maxlength="20" :cursor-spacing="150"
          :placeholder="'请输入' + label + '名称'" confirm-type="done" @confirm="submit" />
        <text class="counter">{{ draft.length }}/20</text>
      </view>
      <text v-if="error" class="validation">{{ error }}</text>
      <view v-if="suggestions.length" class="suggestions">
        <text v-for="name in suggestions" :key="name" :class="['preset', { chosen: draft === name }]"
          @click="draft = name">{{ name }}</text>
      </view>
      <view class="row actions">
        <button class="secondary" @click="emit('close')">取消</button>
        <button class="primary" @click="submit">添加{{ label }}</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";

const props = defineProps({ field: Boolean, names: Array });
const emit = defineEmits(["close", "save"]);
const draft = ref("");
const submitted = ref(false);
const label = computed(() => props.field ? "字段" : "分类");
const suggestions = computed(() => {
  const choices = props.field ? ["保单号", "就诊卡号", "理赔员姓名"] : ["检查报告", "费用清单", "处方单"];
  return choices.filter(name => !props.names.includes(name));
});
const error = computed(() => {
  const name = draft.value.trim();
  if (!name) return submitted.value ? "请输入" + label.value + "名称" : "";
  if (name.length > 20) return "名称不能超过 20 个字";
  if (props.names.includes(name)) return "这个名称已被使用，请换一个";
  return "";
});
function submit() {
  submitted.value = true;
  if (!error.value) emit("save", draft.value.trim());
}
</script>

<style scoped>
@import "./medical.css";
.name-mask { align-items: center; z-index: 98; background: rgba(15, 32, 28, .48); }
.dialog { width: calc(100% - 40px); max-width: 380px; padding: 21px 20px 20px; border-radius: 22px; box-sizing: border-box; background: #fffefa; box-shadow: 0 16px 50px #17231f26; }
.title, .stamp, .name-input, .suggestions { display: flex; align-items: center; gap: 10px; }
.stamp { width: 36px; height: 36px; justify-content: center; background: #e5efe7; border-radius: 11px; }
.help { margin: 12px 0 15px; }
.name-input { padding: 0 13px; background: #fff; border: 1px solid #cfc8bf; border-radius: 12px; }
.name-input:focus-within { border-color: #386956; box-shadow: 0 0 0 3px #38695612; }
.name-input input { flex: 1; min-width: 0; height: 46px; font-size: 16px; outline: none; }
.counter { font-size: 12px; color: #80796f; font-variant-numeric: tabular-nums; }
.name-input.invalid { border-color: #b75030; }
.validation { display: block; margin-top: 7px; color: #a33e23; font-size: 13px; }
.suggestions { flex-wrap: wrap; gap: 7px; margin-top: 13px; }
.preset { border-radius: 8px; padding: 7px 10px; font-size: 13px; color: #686156; background: #f4f1eb; }
.chosen { color: #275844; background: #e0eee6; }
.actions { margin-top: 23px; }
.actions button { margin: 0; font-size: 15px; }
.actions .secondary { flex: 1; color: #62594e; background: #f1ede6; }
.actions .primary { flex: 1.6; }
</style>
