package com.sharevo.app.webshare

import android.content.Context
import android.text.format.Formatter
import com.sharevo.app.transfer.DeviceName
import com.sharevo.app.transfer.PickedFile

/** The HTML page a browser sees. Plain HTML + a little JavaScript for uploads with progress. */
object WebSharePage {

    private fun esc(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")

    fun render(context: Context, token: String, files: List<PickedFile>): String {
        val device = esc(DeviceName.get(context))
        val rows = if (files.isEmpty()) {
            "<p class=\"muted\">لا توجد ملفات مشاركة حالياً • No shared files yet</p>"
        } else {
            files.mapIndexed { i, f ->
                val size = if (f.size >= 0) Formatter.formatShortFileSize(context, f.size) else ""
                """<a class="file" href="/$token/f/$i" download><span class="name">${esc(f.name)}</span><span class="size">$size</span></a>"""
            }.joinToString("\n")
        }
        return """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Sharevo WebShare</title>
<style>
  body{margin:0;font-family:system-ui,-apple-system,"Segoe UI",Tahoma,sans-serif;color:#16204A;
       background:linear-gradient(180deg,#E3EBFC,#C9D6F6 55%,#AFC0EE);min-height:100vh}
  .wrap{max-width:720px;margin:0 auto;padding:20px}
  h1{margin:8px 0 0;font-size:28px} .muted{color:#5A6690}
  .card{background:rgba(255,255,255,.55);border:1px solid rgba(255,255,255,.85);border-radius:24px;padding:18px;margin-top:16px}
  .file{display:flex;justify-content:space-between;gap:12px;padding:12px 14px;border-radius:14px;color:#16204A;
        text-decoration:none;background:rgba(255,255,255,.6);margin-top:8px}
  .file:hover{background:#fff} .name{word-break:break-all} .size{color:#5A6690;white-space:nowrap}
  .btn{display:inline-block;background:linear-gradient(135deg,#4F86FF,#2B4FE0);color:#fff;border:0;border-radius:999px;
       padding:12px 22px;font-size:16px;text-decoration:none;cursor:pointer}
  progress{width:100%;height:10px;margin-top:10px} #log div{margin-top:6px}
</style>
</head>
<body><div class="wrap">
  <h1>Sharevo</h1>
  <div class="muted">$device</div>

  <div class="card">
    <h3>📥 تنزيل الملفات • Download</h3>
    $rows
  </div>

  <div class="card">
    <h3>📤 إرسال ملفات إلى الهاتف • Upload to phone</h3>
    <input type="file" id="pick" multiple>
    <button class="btn" onclick="upload()">إرسال • Send</button>
    <progress id="bar" value="0" max="100" hidden></progress>
    <div id="log" class="muted"></div>
  </div>

  <div class="card">
    <h3>📱 تطبيق Sharevo</h3>
    <a class="btn" href="/$token/app.apk" download>تنزيل التطبيق • Get the app</a>
  </div>
</div>
<script>
async function upload(){
  const files=[...document.getElementById('pick').files];
  const bar=document.getElementById('bar'), log=document.getElementById('log');
  if(!files.length) return;
  bar.hidden=false;
  for(const f of files){
    await new Promise((ok)=>{
      const x=new XMLHttpRequest();
      x.open('PUT','/$token/upload?name='+encodeURIComponent(f.name));
      x.upload.onprogress=e=>{ if(e.lengthComputable) bar.value=e.loaded*100/e.total; };
      x.onload=()=>{ log.insertAdjacentHTML('beforeend','<div>✅ '+f.name.replace(/</g,'&lt;')+'</div>'); ok(); };
      x.onerror=()=>{ log.insertAdjacentHTML('beforeend','<div>❌ '+f.name.replace(/</g,'&lt;')+'</div>'); ok(); };
      x.send(f);
    });
  }
  bar.value=100;
}
</script>
</body></html>"""
    }
}
