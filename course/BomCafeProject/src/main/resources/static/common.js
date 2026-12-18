"use strict";
const $ = s => document.querySelector(s);
const won = v => Number(v).toLocaleString("ko-KR")+"원";
const escapeText = s => String(s).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;').replaceAll("'","&#39;");
const picture = id => '<img src="/menu/'+encodeURIComponent(id)+'.webp" alt="">';
const icons = {
 shop:'<path d="M4 10v11h16V10M2 9l2-6h16l2 6c0 4-5 4-5 0 0 4-5 4-5 0 0 4-5 4-5 0 0 4-5 4-5 0ZM9 21v-6h6v6"/>',
 search:'<circle cx="10" cy="10" r="7"/><path d="m15.5 15.5 6 6"/>',
 refresh:'<path d="M20 9a8.5 8.5 0 1 0 0 6M20 3v6h-6"/>',
 bag:'<path d="M4 8h16l1 13H3L4 8ZM8 10V6a4 4 0 0 1 8 0v4"/>'
};
function icon(key) {return '<svg aria-hidden="true" viewBox="0 0 24 24">'+icons[key]+'</svg>';}
document.querySelectorAll('[data-icon]').forEach(i=>i.outerHTML=icon(i.dataset.icon));
const dialog=$('#dialog');
function popup(content) {
 dialog.innerHTML='<button type="button" aria-label="닫기" class="close">×</button>'+content;
 dialog.querySelector('.close').onclick=()=>dialog.close();
 if(!dialog.open)dialog.showModal();
}
let timer;
function notice(message){
 const el=$('#notice');el.textContent=message;el.className='visible';
 clearTimeout(timer);timer=setTimeout(()=>el.className='',3400);
}
async function api(path,method='GET',body) {
 const reply=await fetch('/api/'+path,{method,cache:'no-store',headers:{'Content-Type':'application/json','X-Bom-Request':'kiosk'},
   body:body===undefined?undefined:JSON.stringify(body)});
 const data=await reply.json().catch(()=>({}));
 if(!reply.ok) {
    const error=new Error(data.error||'처리하지 못했습니다. 다시 시도해 주세요.');
    error.status=reply.status;throw error;
 }
 return data;
}
function options(x) {
 return [({hot:'따뜻하게',ice:'차갑게'})[x.temperature],
   x.shots?'샷 '+x.shots+'개 추가':'',({extra:'휘핑 추가',none:'휘핑 빼기'})[x.whip]].filter(Boolean).join(' · ');
}
function summary(lines,total) {
 return lines.map(l=>'<div class="receipt"><div><b>'+escapeText(l.name)+' × '+l.quantity+'</b><small>'+options(l)+'</small></div><b>'+won(l.subtotal)+'</b></div>').join('')+
 '<div class="sum"><b>합계</b><strong>'+won(total)+'</strong></div>';
}
const serviceLabel = value => value==='takeaway'?'포장':'매장';
