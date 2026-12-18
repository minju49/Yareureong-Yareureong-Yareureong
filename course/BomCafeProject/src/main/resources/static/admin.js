"use strict";
let list=[],filter='전체',page='menus';
const menusPage=$('#management'),orderPage=$('#history');
function session(active){
 $('#login').hidden=active;$('#workspace').hidden=!active;$('#logout').hidden=!active;
 if(!active){
  dialog.close();dialog.innerHTML='';list=[];$('#menuRows').innerHTML='';$('#orderRows').innerHTML='';
  $('#loginForm').reset();$('#loginId').focus();
 }
}
function fail(e){
 if(e.status===401)session(false);
 notice(e.message);
}
async function enter(){
 try{await api('admin/session');session(true);await view('menus');}
 catch(e){session(false);if(e.status!==401)notice(e.message);}
}
$('#loginForm').onsubmit=async e=>{
 e.preventDefault();$('#loginBtn').disabled=true;$('#loginError').textContent='';
 try{
  await api('login','POST',{id:$('#loginId').value,password:$('#password').value});
  session(true);await view('menus');
 }catch(e){$('#loginError').textContent=e.message;}
 finally{$('#password').value='';$('#loginBtn').disabled=false;}
};
$('#logout').onclick=async()=>{
 try{await api('admin/logout','POST',{});session(false);notice('로그아웃했습니다.');}
 catch(e){fail(e);}
};
async function view(next){
 page=next;
 const menu=page==='menus';
 menusPage.hidden=!menu;orderPage.hidden=menu;
 $('#showMenus').classList.toggle('active',menu);$('#showOrders').classList.toggle('active',!menu);
 try{
  if(menu){await api('admin/session');list=(await api('menu-options')).menus;render();}
  else {
   const orders=await api('admin/orders');
   $('#orderRows').innerHTML=orders.map(o=>'<tr><td><b>#'+o.orderId+'</b></td><td>'+o.createdAt+'</td><td>'+serviceLabel(o.serviceType)+'</td><td><b>'+won(o.total)+'</b></td><td><button data-order="'+o.orderId+'" class="secondary">상세</button></td></tr>').join('')||
   '<tr><td colspan="5" class="empty">접수된 주문이 없습니다.</td></tr>';
  }
 }catch(e){fail(e);}
}
function render(){
 const sold=list.filter(m=>m.soldOut).length;
 $('#states').innerHTML=Object.entries({'전체':list.length,'판매 중':list.length-sold,'품절':sold}).map(([k,v])=>'<button data-filter="'+k+'" class="'+(k===filter?'on':'')+'">'+k+' '+v+'</button>').join('');
 const q=$('#menuQuery').value.replaceAll(' ','').trim();
 const items=list.filter(m=>(filter==='전체'||(filter==='품절')===m.soldOut)&&m.name.replaceAll(' ','').includes(q));
 $('#menuRows').innerHTML=items.map(m=>'<tr><td><div class="item">'+picture(m.menuId)+escapeText(m.name)+'</div></td><td>'+m.category+'</td><td><b>'+won(m.price)+'</b></td><td><span class="status '+(m.soldOut?'sold':'')+'">'+(m.soldOut?'품절':'판매 중')+'</span></td><td><button class="secondary" data-edit="'+m.menuId+'">수정</button></td></tr>').join('')||'<tr><td colspan="5" class="empty">해당하는 메뉴가 없습니다.</td></tr>';
}
$('#states').onclick=e=>{if(e.target.dataset.filter){filter=e.target.dataset.filter;render();}};
$('#menuQuery').oninput=render;
$('#showMenus').onclick=()=>view('menus');$('#showOrders').onclick=()=>view('orders');
$('#reload').onclick=()=>view(page);
$('#menuRows').onclick=e=>{
 const m=list.find(m=>m.menuId===e.target.dataset.edit);if(!m)return;
 popup('<form id="edit"><h2>메뉴 수정</h2><div class="choiceHead">'+picture(m.menuId)+'<div><small>'+m.category+'</small><h3>'+escapeText(m.name)+'</h3></div></div>'+
  '<label for="price">판매 가격 (원)</label><input id="price" type="number" min="1" max="1000000" step="1" required value="'+m.price+'">'+
  '<fieldset><legend>판매 상태</legend><div class="choices"><label><input type="radio" name="sold" value="false" '+(!m.soldOut?'checked':'')+'><span>판매 중</span></label><label><input type="radio" name="sold" value="true" '+(m.soldOut?'checked':'')+'><span>품절</span></label></div></fieldset>'+
  '<p class="muted">저장한 내용은 손님의 메뉴판에도 반영됩니다.</p><p id="saveError" class="error" role="alert"></p><button class="big primary" id="save">변경 사항 저장</button></form>');
 $('#edit').onsubmit=async ev=>{
  ev.preventDefault();$('#save').disabled=true;
  const body={price:Number($('#price').value),soldOut:new FormData($('#edit')).get('sold')==='true',revision:m.revision};
  try{
   await api('admin/menus/'+encodeURIComponent(m.menuId),'PUT',body);dialog.close();
   notice(m.name+' 변경 사항을 저장했습니다.');await view('menus');
  }catch(e){
   if(e.status===409||e.status===401){dialog.close();fail(e);if(e.status===409)await view('menus');}
   else{$('#saveError').textContent=e.message;$('#save').disabled=false;}
  }
 };
};
async function detail(id){
 try{
  const {order:o,items}=await api('admin/orders/'+encodeURIComponent(id));
  popup('<h2>주문 #'+o.orderId+'</h2><p class="muted">'+o.createdAt+' · '+serviceLabel(o.serviceType)+'</p>'+summary(items,o.total)+
    '<button class="primary big" id="done">확인</button>');$('#done').onclick=()=>dialog.close();
 }catch(e){fail(e);}
}
$('#orderRows').onclick=e=>{if(e.target.dataset.order)detail(e.target.dataset.order);};
$('#orderQuery').onsubmit=e=>{e.preventDefault();detail($('#orderNo').value);};
window.addEventListener('focus',()=>{if(!$('#workspace').hidden)api('admin/session').catch(fail);});
enter();
