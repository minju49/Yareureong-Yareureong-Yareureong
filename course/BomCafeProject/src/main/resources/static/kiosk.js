"use strict";
let menus=[],fees={},category='전체',mode='dine_in',cart=[],last='',pending=null,refreshing=false,noticeText='';
const lookup=id=>menus.find(m=>m.menuId===id);
const unit=x=>x.expectedPrice+x.shots*fees.extra_shot+(x.whip==='extra'?fees.whipped_cream:0);
const total=()=>cart.reduce((s,x)=>s+x.quantity*unit(x),0);
const cartCount=()=>cart.reduce((s,x)=>s+x.quantity,0);
const steps=(idx,n)=>'<div class="step"><button type="button" data-i="'+idx+'" data-add="-1" aria-label="수량 줄이기">−</button><b>'+n+'</b><button type="button" data-i="'+idx+'" data-add="1" aria-label="수량 늘리기">＋</button></div>';

function drawMenus(){
 const q=$('#search').value.trim().replaceAll(' ','');
 const matches=menus.filter(m=>(category==='전체'||m.category===category)&&m.name.replaceAll(' ','').includes(q));
 $('#categories').innerHTML=['전체',...new Set(menus.map(m=>m.category))].map(c=>'<button class="'+(c===category?'active':'')+'">'+c+'</button>').join('');
 $('#menuGrid').innerHTML=matches.map(m=>'<button data-id="'+m.menuId+'" class="product" '+(m.soldOut?'disabled':'')+'>'+
 picture(m.menuId)+'<span>'+escapeText(m.name)+'</span><b>'+won(m.price)+'</b>'+(m.soldOut?'<em>품절</em>':'')+'</button>').join('')||'<p class="empty">검색한 메뉴가 없어요.</p>';
}
function drawCart(){
 $('#itemCount').textContent=cartCount();
 $('#cartItems').innerHTML=cart.map((x,i)=>{
  const m=lookup(x.menuId);
  return '<article>'+picture(x.menuId)+'<div><b>'+escapeText(m.name)+'</b>'+
   '<small>'+(m.soldOut?'<em>품절</em> ':'' )+options(x)+'</small><div class="row">'+steps(i,x.quantity)+'<b>'+won(unit(x)*x.quantity)+'</b></div></div>'+
   '<button class="remove" data-del="'+i+'" aria-label="삭제">×</button></article>';
 }).join('')||'<div class="empty">'+icon('bag')+'<p>원하는 메뉴를 담아 주세요.</p></div>';
 const sold=cart.some(x=>lookup(x.menuId).soldOut);
 $('#cartNotice').textContent=sold?'품절된 메뉴를 빼고 주문해 주세요.':noticeText;
 $('#total').textContent=won(total());
 $('#mobileCart').textContent='장바구니 보기  '+cartCount()+'개  '+won(total());
 $('#review').disabled=sold||!cart.length;
 $('#clear').disabled=!cart.length;
}
async function load() {
 if(refreshing)return;
 refreshing=true;
 try{
  const data=await api('menu-options'),fp=JSON.stringify(data);
  if(fp===last)return;
  last=fp;menus=data.menus;fees=data.fees;
  for(const x of cart) {
   const m=lookup(x.menuId);
   if(m.price!==x.expectedPrice){
    noticeText=m.name+' 가격이 '+won(m.price)+'으로 바뀌었어요. 금액을 확인해 주세요.';
    x.expectedPrice=m.price;
   }
  }
  drawMenus();drawCart();
 }catch(e){notice('메뉴를 불러오지 못했어요. 연결을 확인해 주세요.');}
 finally{refreshing=false;}
}
function choose(id) {
 const m=lookup(id);
 if(!m||m.soldOut)return;
 const fields=(title,key,values)=>'<fieldset><legend>'+title+'</legend><div class="choices">'+values.map(([val,label],i)=>
  '<label><input type="radio" name="'+key+'" value="'+val+'" '+(!i?'checked':'')+'><span>'+label+'</span></label>').join('')+'</div></fieldset>';
 popup('<form id="pick"><div class="choiceHead">'+picture(id)+'<div><h2>'+escapeText(m.name)+'</h2><b>'+won(m.price)+'</b></div></div>'+
 (m.temperatures.length?fields('온도','temp',m.temperatures.map(t=>[t,t==='hot'?'따뜻하게':'차갑게'])):'')+
 (m.allowShot?fields('샷 추가 · 1개 '+won(fees.extra_shot),'shots',[[0,'없음'],[1,'1개'],[2,'2개'],[3,'3개']]):'')+
 (m.allowWhip?fields('휘핑크림','whip',[['normal',m.defaultWhipped?'기본 포함':'기본'],['extra','추가 +'+won(fees.whipped_cream)],['none','빼기']]):'')+
 '<div class="row quantity"><b>수량</b><div id="quantity"></div></div><button id="addCart" class="big primary"></button></form>');
 let n=1,x;
 function update(){
  const f=new FormData($('#pick'));
  x={menuId:id,temperature:f.get('temp')||'',shots:+f.get('shots')||0,whip:f.get('whip')||'normal',quantity:n,expectedPrice:m.price};
  $('#quantity').innerHTML=steps(0,n);
  $('#addCart').textContent=won(n*unit(x))+' 담기';
 }
 $('#quantity').onclick=e=>{if(e.target.dataset.add){n=Math.min(99,Math.max(1,n+Number(e.target.dataset.add)));update();}};
 $('#pick').onchange=update;
 $('#pick').onsubmit=e=>{
  e.preventDefault();
  const current=lookup(id);
  if(current.revision!==m.revision){dialog.close();notice('메뉴가 변경됐어요. 다시 골라 주세요.');return;}
  const same=cart.find(a=>a.menuId===id&&a.temperature===x.temperature&&a.whip===x.whip&&a.shots===x.shots);
  if(same&&same.quantity+n>99){notice('같은 메뉴는 99개까지 담을 수 있어요.');return;}
  if(same)same.quantity+=n;else cart.push(x);
  dialog.close();drawCart();notice(m.name+' 담았어요.');
 };
 update();
}
$('#service').onclick=e=>{if(e.target.dataset.mode){mode=e.target.dataset.mode;$('#service .on').classList.remove('on');e.target.classList.add('on');}};
$('#search').oninput=()=>{category='전체';drawMenus();};
$('#categories').onclick=e=>{if(e.target.tagName==='BUTTON'){category=e.target.textContent;$('#search').value='';drawMenus();}};
$('#menuGrid').onclick=e=>{const b=e.target.closest('button[data-id]');if(b)choose(b.dataset.id);};
$('#cartItems').onclick=e=>{
 const d=e.target.dataset;
 if(d.del!=null)cart.splice(+d.del,1);
 else if(d.add)cart[d.i].quantity=Math.min(99,Math.max(1,cart[d.i].quantity+Number(d.add)));
 if(!cart.length)noticeText='';
 drawCart();
};
$('#clear').onclick=()=>{cart=[];noticeText='';drawCart();};
$('#review').onclick=async()=>{
 const snapshot={items:structuredClone(cart),serviceType:mode,expectedTotal:total()};
 const key=JSON.stringify(snapshot);
 if(!pending||key!==pending.key)pending={key,requestId:crypto.randomUUID()};
 snapshot.requestId=pending.requestId;
 $('#review').disabled=true;
 try{
  const q=await api('orders/quote','POST',snapshot);
  if(q.total!==snapshot.expectedTotal)throw Error('금액이 변경됐어요. 다시 확인해 주세요.');
  popup('<h2>주문 확인 · '+serviceLabel(mode)+'</h2>'+summary(q.items,q.total)+
   '<p class="muted">시연 주문으로 실제 결제되지 않아요.</p><button id="place" class="primary big">주문 확정</button>');
  $('#place').onclick=async()=>{
   $('#place').disabled=true;
   try{
    const result=await api('orders','POST',snapshot);
    pending=null; cart=[]; noticeText='';drawCart();
    popup('<div class="success"><h2>주문이 접수됐어요</h2><p>주문번호</p><strong id="orderId">'+result.orderId+'</strong><p>'+serviceLabel(snapshot.serviceType)+' · '+won(result.total)+'</p><button class="primary big" id="newOrder">새 주문</button></div>');
    $('#newOrder').onclick=()=>dialog.close();
    $('#service button').click();category='전체';$('#search').value='';drawMenus();
   }catch(e){dialog.close();notice(e.message);await load();}
  };
 }catch(e){notice(e.message);await load();}
 finally{drawCart();}
};
load();setInterval(load,3000);window.addEventListener('focus',load);
