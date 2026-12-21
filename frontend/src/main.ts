import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { ElButton, ElInput, ElTable, ElTableColumn } from 'element-plus'
import { setWorkerUrl } from 'maplibre-gl'
import maplibreWorkerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url'
import 'element-plus/dist/index.css'
import 'maplibre-gl/dist/maplibre-gl.css'
import './styles.css'
import App from './App.vue'
import router from './router'

setWorkerUrl(maplibreWorkerUrl)

const app = createApp(App)
app.component('ElButton', ElButton)
app.component('ElInput', ElInput)
app.component('ElTable', ElTable)
app.component('ElTableColumn', ElTableColumn)

app
  .use(createPinia())
  .use(router)
  .mount('#app')
