# 鍏綉閮ㄧ讲

鍖楁枟杞﹁締鐩戠骞冲彴閲囩敤鈥滃墠绔?GitHub Pages + 鍚庣 Northflank鈥濈殑鍏嶈垂婕旂ず閮ㄧ讲鏂瑰紡锛?
- 鍓嶇锛歏ue 3 鏋勫缓鍚庣殑闈欐€佹枃浠讹紝鐢?GitHub Pages 鎻愪緵 HTTPS 璁块棶銆?- 鍚庣锛歋pring Boot 瀹瑰櫒锛岀敱 Northflank Sandbox 鍏嶈垂鏈嶅姟甯搁┗杩愯銆?- 鏁版嵁搴擄細婕旂ず鐜浣跨敤瀹瑰櫒鍐呯殑 H2 鏂囦欢鏁版嵁搴擄紝瀹瑰櫒閲嶅惎鍚庢暟鎹細閲嶇疆銆?- 808 TCP 缃戝叧锛氬湪绾跨幆澧冨叧闂紝鐢卞唴缃ā鎷熻溅杈嗘帹婕斾綅缃紱鏈湴杩愯鏃朵粛鍙紑鍚?8686 绔彛銆?
## 1. 鎺ㄩ€佸埌 GitHub

浠撳簱鏍圭洰褰曞簲涓?`beidou-fleet`锛屼笉瑕佹彁浜?`backend/target`銆乣backend/data`銆乣frontend/node_modules`銆乣work` 绛夌洰褰曘€?
```powershell
cd D:\Software\AI\codex\projects\java-fullstack\beidou-vehicle-monitoring-platform\beidou-fleet
git init -b main
git add .
git commit -m "Prepare public demo deployment"
git remote add origin https://github.com/chenyue-dev/beidou-vehicle-monitoring-platform.git
git push -u origin main
```

## 2. 鍦?Northflank 鍒涘缓鍚庣鏈嶅姟

鍓嶆彁锛氬凡娉ㄥ唽 Northflank锛屽苟瀹屾垚鏀粯鏂瑰紡楠岃瘉锛圫andbox 鍏嶈垂妗ｄ笉浼氫富鍔ㄦ墸璐癸級銆?
1. 鍒涘缓 Sandbox 椤圭洰锛屽尯鍩熷缓璁€夋嫨 **Singapore**銆?2. 鏂板缓涓€涓粠 Git 浠撳簱閮ㄧ讲鐨?Service锛岃繛鎺?`chenyue-dev/beidou-vehicle-monitoring-platform`銆?3. 鏋勫缓璁剧疆锛?   - Build type锛欴ockerfile
   - Dockerfile location锛歚/backend/Dockerfile`
   - Build context锛歚/backend`
4. 杩愯璧勬簮锛氬缓璁?`0.5 vCPU / 1 GB`锛堟寜 Northflank 鍏紑鍗曚环绾?12 缇庡厓/鏈堬紝澶勪簬鍏嶈垂妗?20 缇庡厓棰濆害鍐咃級銆?5. 绔彛锛氭坊鍔犲叕寮€ HTTP 绔彛 `8080`銆?6. 鍋ュ悍妫€鏌ヨ矾寰勶細`/actuator/health`銆?7. 杩愯鐜鍙橀噺锛?
| 鍙橀噺 | 鍊?|
|---|---|
| `JWT_SECRET` | 涓€涓?32 瀛楃浠ヤ笂鐨勯殢鏈哄瓧绗︿覆锛屼笉瑕佷娇鐢ㄤ粨搴撻粯璁ゅ€?|
| `CORS_ALLOWED_ORIGIN_PATTERNS` | `https://chenyue-dev.github.io` |
| `JT808_GATEWAY_ENABLED` | `false` |
| `DEMO_SIMULATION_ENABLED` | `true` |

閮ㄧ讲瀹屾垚鍚庤褰?Northflank 鐢熸垚鐨?HTTPS 鍏綉鍦板潃锛屼緥濡傦細

```text
https://beidou-backend-xxxxx.northflank.app
```

妫€鏌ュ悗绔槸鍚﹀氨缁細

```powershell
curl.exe https://beidou-backend-xxxxx.northflank.app/actuator/health
```

## 3. 寮€鍚?GitHub Pages 骞跺～鍐欏悗绔湴鍧€

1. 鍦?GitHub 浠撳簱鐨?**Settings 鈫?Pages** 涓紝鎶?Source 璁句负 **GitHub Actions**銆?2. 鍦?**Settings 鈫?Secrets and variables 鈫?Actions 鈫?Variables** 鏂板缓浠撳簱鍙橀噺锛?
   - 鍚嶇О锛歚BEIDOU_API_BASE`
   - 鍊硷細涓婁竴姝ヨ褰曠殑 Northflank HTTPS 鍦板潃锛岀粨灏句笉瑕佸甫 `/`

3. 鎺ㄩ€佷唬鐮佹垨鎵嬪姩杩愯 **Actions 鈫?Deploy frontend to GitHub Pages 鈫?Run workflow**銆?4. 閮ㄧ讲鎴愬姛鍚庤闂細

```text
https://chenyue-dev.github.io/beidou-vehicle-monitoring-platform/
```

婕旂ず璐﹀彿锛氱鎴?`demo-park`锛岀敤鎴峰悕 `admin`锛屽瘑鐮?`demo123`銆?
## 4. 楠岃瘉娓呭崟

- [ ] 椤甸潰鑳芥墦寮€锛岀櫥褰曟垚鍔熴€?- [ ] 鎸囨尌涓績杞﹁締浣嶇疆浼氶殢鍐呯疆妯℃嫙鎺ㄦ紨鍙樺寲銆?- [ ] 娴忚鍣?Network 涓?SSE 璇锋眰鎸囧悜 Northflank 鐨?`/api/stream/fleet`锛岀姸鎬佹寔缁繛鎺ャ€?- [ ] 鍘嗗彶杞ㄨ抗銆佸憡璀﹀缃€?08 鎶ユ枃璇婃柇椤甸潰鍧囧彲璁块棶銆?- [ ] 鍒锋柊 `/beidou-fleet/tracks` 杩欑被鍓嶇璺敱鏃讹紝GitHub Pages 鐨?`404.html` 鍥為€€鑳芥甯稿姞杞介〉闈€?
## 5. 鍚庣画鍙€夐」

- 缁戝畾鑷畾涔夊煙鍚嶅悗锛屾妸鏂板煙鍚?Origin 鍔犲叆 `CORS_ALLOWED_ORIGIN_PATTERNS`锛堥€楀彿鍒嗛殧锛夛紝鍓嶇閲嶆柊鏋勫缓鏃舵妸 `VITE_API_BASE` 鎸囧悜鍚庣鍩熷悕銆?- 闇€瑕佹寔涔呬繚瀛樻紨绀烘暟鎹椂锛屽彲缁?Northflank 鏈嶅姟鎸傝浇鎸佷箙鍗峰埌 `/app/data`锛屾垨灏?`DB_URL` 鎸囧悜鍏嶈垂鐨?PostgreSQL 鏈嶅姟銆?- 闇€瑕佹紨绀虹湡瀹?808 TCP 鎺ュ叆鏃讹紝浠嶅缓璁湰鍦拌繍琛?`java -jar` 涓?`node tools/jt808-simulator.mjs`锛汵orthflank 鍏嶈垂 HTTP 鏈嶅姟鍙毚闇茬綉椤电鍙ｃ€?