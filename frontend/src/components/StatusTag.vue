<script setup>
import { computed } from 'vue'
import { statusText, statusType } from '@/utils/format'

const props = defineProps({
  dict: { type: Object, required: true },
  code: { type: String, default: '' },
})

const text = computed(() => statusText(props.dict, props.code))
const type = computed(() => statusType(props.dict, props.code))
</script>

<template>
  <el-tag :type="type" effect="light" size="small">{{ text }}</el-tag>
</template>
