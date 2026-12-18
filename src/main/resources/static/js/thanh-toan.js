// File JavaScript xử lý tương tác giao diện: thanh-toan.js
(() => {
 const form=document.getElementById('checkoutForm');if(!form)return;
 document.title='Thanh toán · F6S Store';
 const money=n=>new Intl.NumberFormat('vi-VN').format(Number(n||0))+' ₫';
 const delivery=form.querySelector('[data-delivery-address]'),bank=form.querySelector('#bankInfo'),dialog=form.querySelector('#checkout-vouchers');
 const message=form.querySelector('[data-checkout-message]'),voucher=form.elements.voucherCode,inlineVouchers=form.querySelector('[data-inline-vouchers]');
 const inlineBox=form.querySelector('#checkoutVoucherBox'),inlineApplyBtn=form.querySelector('[data-apply-inline-voucher]'),dialogInput=dialog.querySelector('#voucherCodeInput');
 const buttons=[...form.querySelectorAll('[data-delivery-submit]')],blocked=form.dataset.cartBlocked==='true';
 let request,revision=0,timer,loading=false,selectedName='',options=[...form.querySelectorAll('[data-checkout-seed-voucher]')].map(el=>({
  code:el.dataset.code||'',name:el.dataset.name||'',discountType:el.dataset.discountType||'',discountValue:Number(el.dataset.discountValue||0),
  maxDiscount:el.dataset.maxDiscount?Number(el.dataset.maxDiscount):null,minOrderValue:Number(el.dataset.minOrderValue||0),
  discountAmount:Number(el.dataset.discountAmount||0),missingAmount:Number(el.dataset.missingAmount||0),
  eligible:el.dataset.eligible==='true',best:el.dataset.best==='true',message:el.dataset.message||''
 })),manualCleared=false;
 // Xử lý chức năng checkout code
 function resolveCheckoutCode(raw){
  if(!raw)return '';
  const trimmed=String(raw).trim();
  const m=trimmed.match(/\(([A-Za-z0-9_-]+)\)\s*$/);
  if(m)return m[1];
  const found=options.find(o=>(o.code&&o.code.toUpperCase()===trimmed.toUpperCase())||(o.name&&o.name.toUpperCase()===trimmed.toUpperCase()));
  return found?found.code:trimmed;
 }
 // Định dạng hiển thị box text
 function formatBoxText(code,name){
  if(!code)return '';
  if(name&&name.trim()&&name.trim().toUpperCase()!==code.trim().toUpperCase())return name.trim()+' ('+code.trim().toUpperCase()+')';
  return code.trim().toUpperCase();
 }
 const startupBest=(!voucher.value&&!manualCleared)?(options.find(o=>o.eligible&&o.best)||options.find(o=>o.eligible)):null;
 if(startupBest){
  voucher.value=startupBest.code;
  const formatted=formatBoxText(startupBest.code,startupBest.name);
  if(inlineBox)inlineBox.value=formatted;
  if(dialogInput)dialogInput.value=formatted;
 }
 // Xử lý thanh toán payment
 const payment=()=>form.querySelector('[name=paymentMethod]:checked')?.value;
 // Xử lý chức năng csrf
 const csrf=()=>form.querySelector('[name=_csrf]')?.value||document.querySelector('meta[name=_csrf]')?.content;
 // Xử lý chức năng text
 function text(selector,value){form.querySelectorAll(selector).forEach(el=>el.textContent=value);}
 // Xử lý chức năng lock
 function lock(){buttons.forEach(b=>b.disabled=blocked||loading||Boolean(form.dataset.submitting));}
 // Xử lý chức năng to
 function deliverTo(){
  const province=form.querySelector('[data-delivery-province]'),ward=form.querySelector('[data-delivery-ward]'),street=form.querySelector('[data-delivery-street]');
  text('[data-deliver-to]',[street.value.trim(),ward.value?ward.selectedOptions[0]?.text:'',province.value?province.selectedOptions[0]?.text:''].filter(Boolean).join(', ')||'Vui lòng nhập địa chỉ nhận hàng');
 }
 // Xử lý chức năng qr
 function showQr(qr){
  const canvas=form.querySelector('[data-checkout-qr]'),details=form.querySelector('[data-qr-details]');
  if(canvas)canvas.hidden=!qr.configured;if(details)details.hidden=!qr.configured;text('[data-qr-message]',qr.message||'');
  if(qr.configured){window.drawVietQr(canvas,qr.payload);text('[data-qr-amount]',money(qr.amount));text('[data-qr-bank]',qr.bankName);text('[data-qr-owner]',qr.accountName);text('[data-qr-account]',qr.account);text('[data-qr-content]',qr.content);}
 }
 // Xử lý chức năng preview
 async function preview(code=voucher.value,closeOnSuccess=false){
  code=resolveCheckoutCode(code);
  clearTimeout(timer);request?.abort();request=new AbortController();const current=++revision;loading=true;lock();
  const data=new URLSearchParams(new FormData(form));data.set('voucherCode',code);data.set('_csrf',csrf());
  try{
   const response=await fetch('/checkout/preview',{method:'POST',headers:{Accept:'application/json','Content-Type':'application/x-www-form-urlencoded'},body:data,signal:request.signal});
   if(!response.headers.get('content-type')?.includes('json'))throw Error('Phiên làm việc đã hết hạn. Vui lòng tải lại trang.');
   const result=await response.json();if(current!==revision)return;if(!response.ok)throw Error(result.message||'Chưa cập nhật được đơn hàng. Vui lòng thử lại.');
   const p=result.pricing;
   voucher.value=p.valid?code.trim().toUpperCase():'';
   text('[data-subtotal]',money(p.subtotal));text('[data-total]',money(p.total));text('[data-discount]','− '+money(p.discountAmount));
   text('[data-shipping-fee]',p.shipping&&p.shipping.freeShip?'Miễn phí (0 ₫)':money(p.shippingFee));
   updateOrderButtonLabel();
   const discRow=form.querySelector('[data-discount-row]');if(discRow)discRow.hidden=!p.valid||Number(p.discountAmount)===0;
   message.textContent=p.valid?'':p.message;
   if(p.valid&&code){
    const cleanCode=code.trim().toUpperCase();
    selectedName=options.find(o=>o.code.toUpperCase()===cleanCode)?.name||code.trim();
    const boxText=formatBoxText(cleanCode,selectedName);
    if(inlineBox)inlineBox.value=boxText;
    if(dialogInput)dialogInput.value=boxText;
    text('[data-selected-voucher]',selectedName+' · −'+money(p.discountAmount));
    text('[data-discount-label]','Giảm voucher ('+selectedName+')');
   }else{
    selectedName='';
    if(!code){if(inlineBox)inlineBox.value='';if(dialogInput)dialogInput.value='';}
    text('[data-selected-voucher]','Chọn voucher');
    text('[data-discount-label]','Giảm voucher');
   }
   renderInlineVouchers();
   showQr(result.qr);
   if(closeOnSuccess&&p.valid){dialog.close();form.querySelector('[data-open-vouchers]').focus();}
   else if(!p.valid)dialog.querySelector('[data-voucher-list-message]').textContent=p.message;
  }catch(error){if(error.name!=='AbortError'&&current===revision){message.textContent=error.message;dialog.querySelector('[data-voucher-list-message]').textContent=error.message;form.querySelector('[data-checkout-qr]').hidden=true;}}
  finally{if(current===revision){loading=false;lock();}}
 }
 // Xử lý chức năng schedule
 function schedule(){clearTimeout(timer);timer=setTimeout(()=>preview(),250);}
 // Cập nhật order button label
 function updateOrderButtonLabel() {
  const label = payment() === 'VNPAY' ? 'Thanh toán qua VNPay' : 'Đặt hàng';
  text('[data-order-button-label]', label);
 }
 // Xử lý thanh toán changed
 function paymentChanged(){
  if (bank) {
   bank.hidden=payment()!=='BANK_TRANSFER';
   if(!bank.hidden)preview();
  }
  updateOrderButtonLabel();
 }
 form.querySelectorAll('[name=paymentMethod]').forEach(r=>r.addEventListener('change',paymentChanged));
 if(!payment()){
  const codInput = form.querySelector('[name=paymentMethod][value=COD]');
  if(codInput && !codInput.disabled) codInput.checked = true;
  else {
   const vnpayInput = form.querySelector('[name=paymentMethod][value=VNPAY]');
   if(vnpayInput) vnpayInput.checked = true;
  }
 }
 updateOrderButtonLabel();
 if (bank) bank.hidden=payment()!=='BANK_TRANSFER';
 form.querySelectorAll('[data-address-card]').forEach(r=>r.addEventListener('change',()=>{
  const d=r.dataset;form.elements.receiverName.value=d.receiver||'';form.elements.phone.value=d.phone||'';
  delivery.dispatchEvent(new CustomEvent('delivery:select-address',{detail:{provinceId:d.province||'',wardId:d.ward||'',streetAddress:d.address||'',latitude:d.latitude||'',longitude:d.longitude||'',coordinateSource:d.source||''}}));
  const save=form.querySelector('[data-save-address]');if(save){save.checked=false;save.closest('label').hidden=Boolean(r.value);}
  deliverTo();schedule();
 }));
 const save=form.querySelector('[data-save-address]');if(save)save.closest('label').hidden=Boolean(form.querySelector('[name=shippingAddressId]:checked')?.value);
 form.addEventListener('input',event=>{if(event.target.matches('[data-delivery-street]'))deliverTo();});
 delivery.addEventListener('delivery:changed',()=>{deliverTo();schedule();});
 delivery.addEventListener('change',()=>{deliverTo();schedule();});deliverTo();

 const btnQuickSave = document.getElementById('btn-quick-save-address');
 const msgQuickSave = document.getElementById('quick-save-address-msg');
 if (btnQuickSave) {
  btnQuickSave.addEventListener('click', async () => {
   const receiverName = form.elements.receiverName?.value?.trim();
   const phone = form.elements.phone?.value?.trim();
   const province = form.querySelector('[data-delivery-province]')?.value;
   const ward = form.querySelector('[data-delivery-ward]')?.value;
   const street = form.querySelector('[data-delivery-street]')?.value?.trim();
   const lat = form.querySelector('[data-delivery-latitude]')?.value;
   const lng = form.querySelector('[data-delivery-longitude]')?.value;
   const src = form.querySelector('[data-delivery-source]')?.value;

   if (!receiverName || !phone || !province || !ward || !street) {
    if (msgQuickSave) {
     msgQuickSave.textContent = 'Vui lòng điền đủ họ tên, SĐT, tỉnh/thành, phường/xã và số nhà/đường!';
     msgQuickSave.className = 'small text-danger';
    }
    return;
   }

   btnQuickSave.disabled = true;
   if (msgQuickSave) {
    msgQuickSave.textContent = 'Đang lưu địa chỉ…';
    msgQuickSave.className = 'small text-muted';
   }

   try {
    const formData = new URLSearchParams();
    formData.append('receiverName', receiverName);
    formData.append('phone', phone);
    formData.append('provinceId', province);
    formData.append('wardId', ward);
    formData.append('streetAddress', street);
    if (lat) formData.append('latitude', lat);
    if (lng) formData.append('longitude', lng);
    if (src) formData.append('coordinateSource', src);

    const res = await fetch('/shipping/addresses/quick-save', {
     method: 'POST',
     headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      'X-CSRF-TOKEN': csrf()
     },
     body: formData.toString()
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.message || 'Lỗi khi lưu địa chỉ');

    const list = document.getElementById('checkout-address-list');
    const cardNew = document.getElementById('card-new-address');
    if (list && cardNew) {
     const label = document.createElement('label');
     label.className = 'checkout-radio address-card';
     label.innerHTML = `
      <input type="radio" name="shippingAddressId" value="${data.id}" data-address-card
             data-receiver="${data.receiverName}" data-phone="${data.phone}"
             data-address="${data.displayStreetAddress || data.fullAddress}"
             data-ward="${data.wardId || ''}" data-province="${data.provinceId || ''}"
             data-latitude="${data.latitude || ''}" data-longitude="${data.longitude || ''}"
             data-source="${data.source || ''}">
      <span><strong>${data.receiverName}</strong><span> · ${data.phone}</span> <span class="address-full">${data.fullAddress}</span></span>
     `;
     list.insertBefore(label, cardNew);

     const newRadio = label.querySelector('input');
     newRadio.addEventListener('change', () => {
      form.elements.receiverName.value = data.receiverName || '';
      form.elements.phone.value = data.phone || '';
      delivery.dispatchEvent(new CustomEvent('delivery:select-address', {
       detail: {
        provinceId: data.provinceId || '',
        wardId: data.wardId || '',
        streetAddress: data.displayStreetAddress || '',
        latitude: data.latitude || '',
        longitude: data.longitude || '',
        coordinateSource: data.source || ''
       }
      }));
      const save=form.querySelector('[data-save-address]');if(save){save.checked=false;save.closest('label').hidden=true;}
      deliverTo();
     });
     newRadio.checked = true;
     newRadio.dispatchEvent(new Event('change', { bubbles: true }));
    }

    if (msgQuickSave) {
     msgQuickSave.textContent = 'Đã lưu địa chỉ thành công! Bạn có thể chọn "+ Dùng địa chỉ khác" để thêm tiếp.';
     msgQuickSave.className = 'small text-success fw-bold';
    }
   } catch (err) {
    if (msgQuickSave) {
     msgQuickSave.textContent = err.message;
     msgQuickSave.className = 'small text-danger';
    }
   } finally {
    btnQuickSave.disabled = false;
   }
  });
 }
 const toggle=form.querySelector('.checkout-order-toggle'),items=form.querySelector('#checkout-items'),mobile=matchMedia('(max-width:991.98px)');
 // Xử lý chức năng summary
 function summary(){items.hidden=mobile.matches;toggle.setAttribute('aria-expanded',String(!items.hidden));}summary();mobile.addEventListener('change',summary);
 toggle.addEventListener('click',()=>{if(!mobile.matches)return;items.hidden=!items.hidden;toggle.setAttribute('aria-expanded',String(!items.hidden));});
 const list=dialog.querySelector('[data-voucher-list]'),listMessage=dialog.querySelector('[data-voucher-list-message]');let optionRequest;
 // Xử lý chức năng node
 function voucherNode(o){
  const button=document.createElement('button');button.type='button';button.className='checkout-voucher-option';button.disabled=!o.eligible;button.dataset.code=o.code;
  // Xử lý chức năng line
  function line(tag,cls,value){const node=document.createElement(tag);node.className=cls;node.textContent=value;button.append(node);}
  if(o.best)line('span','voucher-best','Tốt nhất');
  line('strong','',o.name);line('span','voucher-discount','−'+money(o.discountAmount));
  line('span','voucher-detail','Mã: '+o.code);line('span','voucher-detail','Đơn tối thiểu '+money(o.minOrderValue));
  if(o.discountType==='PERCENT'&&o.maxDiscount)line('span','voucher-detail','Giảm '+o.discountValue+'% (tối đa '+money(o.maxDiscount)+')');
  if(!o.eligible)line('span','voucher-detail',Number(o.missingAmount)>0?'Mua thêm '+money(o.missingAmount)+' để dùng':o.message);
  button.addEventListener('click',()=>preview(o.code,true));return button;
 }
 // Xử lý chức năng vouchers
 function positionVouchers(){
  dialog.style.margin='auto';
  dialog.style.left='';
  dialog.style.top='';
 }
 window.addEventListener('resize',()=>{if(dialog.open)positionVouchers();});
 dialog.addEventListener('click',event=>{if(event.target===dialog)dialog.close();});
 // Hiển thị giao diện inline vouchers
 function renderInlineVouchers(){
  if(!inlineVouchers)return;
  inlineVouchers.replaceChildren();
  if(!options||!options.length)return;
  const activeCode=(voucher.value||'').trim().toUpperCase();
  options.forEach(o=>{
   const isSelected=Boolean(activeCode&&o.code.toUpperCase()===activeCode);
   const row=document.createElement('div');
   row.className='p-2 rounded border d-flex justify-content-between align-items-center gap-2 small '+(isSelected?'border-success bg-success-subtle':o.eligible?'border-primary-subtle bg-white':'bg-light text-muted');
   if(o.eligible&&!isSelected)row.style.cursor='pointer';
   const left=document.createElement('div');left.className='min-w-0';
   const top=document.createElement('div');top.className='d-flex align-items-center flex-wrap gap-1';
   const strong=document.createElement('strong');strong.className=isSelected?'text-success':o.eligible?'text-dark':'text-secondary';strong.textContent=o.name||o.code;top.appendChild(strong);
   const badge=document.createElement('span');badge.className='badge bg-light text-secondary border';badge.textContent=o.code;top.appendChild(badge);
   if(o.best&&o.eligible){const best=document.createElement('span');best.className='badge bg-danger-subtle text-danger border border-danger-subtle';best.textContent='Tốt nhất';top.appendChild(best);}
   left.appendChild(top);
   const sub=document.createElement('div');sub.className='small '+(o.eligible?'text-success':'text-muted');
   sub.textContent=o.eligible?('Giảm '+money(o.discountAmount)):(Number(o.missingAmount)>0?'Đơn tối thiểu '+money(o.minOrderValue)+' · Mua thêm '+money(o.missingAmount):(o.message||'Đơn tối thiểu '+money(o.minOrderValue)));
   left.appendChild(sub);
   const btn=document.createElement('button');btn.type='button';
   if(isSelected){btn.className='btn btn-sm btn-outline-success py-0 px-2 text-nowrap';btn.textContent='Bỏ chọn';btn.addEventListener('click',ev=>{ev.stopPropagation();manualCleared=true;preview('',false);});}
   else if(o.eligible){btn.className='btn btn-sm btn-primary py-0 px-2 text-nowrap';btn.textContent='Chọn';const pick=()=>{manualCleared=false;preview(o.code,false);};btn.addEventListener('click',ev=>{ev.stopPropagation();pick();});row.addEventListener('click',pick);}
   else{btn.className='btn btn-sm btn-outline-secondary py-0 px-2 text-nowrap';btn.disabled=true;btn.textContent='Chưa đủ ĐK';}
   row.append(left,btn);inlineVouchers.appendChild(row);
  });
 }
 form.querySelector('[data-open-vouchers]').addEventListener('click',async()=>{
  dialog.showModal();listMessage.textContent='Đang tải voucher…';list.replaceChildren();optionRequest?.abort();optionRequest=new AbortController();
  positionVouchers();
  try{const response=await fetch('/checkout/vouchers',{headers:{Accept:'application/json'},signal:optionRequest.signal});const data=await response.json();if(!response.ok)throw Error(data.message||'Chưa tải được voucher.');options=data;list.replaceChildren(...data.map(voucherNode));listMessage.textContent=data.length?'':'Chưa có voucher đang có hiệu lực.';renderInlineVouchers();positionVouchers();}
  catch(error){if(error.name!=='AbortError'){if(options.length){list.replaceChildren(...options.map(voucherNode));listMessage.textContent='';}else listMessage.textContent=error.message;}}
 });
 dialog.querySelector('[data-close-vouchers]').addEventListener('click',()=>dialog.close());
 dialog.addEventListener('close',()=>{optionRequest?.abort();form.querySelector('[data-open-vouchers]').focus();});
 dialog.querySelector('[data-apply-checkout-voucher]').addEventListener('click',()=>{manualCleared=!dialogInput.value.trim();preview(resolveCheckoutCode(dialogInput.value),true);});
 dialogInput.addEventListener('keydown',event=>{if(event.key==='Enter'&&!event.isComposing){event.preventDefault();manualCleared=!event.target.value.trim();preview(resolveCheckoutCode(event.target.value),true);}});
 if(inlineApplyBtn&&inlineBox){
  inlineApplyBtn.addEventListener('click',()=>{manualCleared=!inlineBox.value.trim();preview(resolveCheckoutCode(inlineBox.value),false);});
  inlineBox.addEventListener('keydown',event=>{if(event.key==='Enter'&&!event.isComposing){event.preventDefault();manualCleared=!inlineBox.value.trim();preview(resolveCheckoutCode(inlineBox.value),false);}});
 }
 dialog.querySelector('[data-clear-voucher]').addEventListener('click',()=>{manualCleared=true;preview('',true);});
 form.addEventListener('submit',event=>{
  if(event.defaultPrevented)return;if(blocked||loading||form.dataset.submitting){event.preventDefault();return;}
  let invalid=null;const radios=new Set();
  form.querySelectorAll('[required]').forEach(field=>{
   if(field.type==='radio'){if(radios.has(field.name))return;radios.add(field.name);}
   const missing=field.type==='radio'?!form.querySelector('[name='+field.name+']:checked'):!field.value.trim();
   const error=missing?'Vui lòng nhập thông tin này.':field.validity.typeMismatch?'Giá trị không đúng định dạng.':'';
   const slot=(field.getAttribute('aria-describedby')||field.name+'-error').split(/\s+/).map(id=>document.getElementById(id)).find(Boolean);if(slot)slot.textContent=error;
   field.setAttribute('aria-invalid',String(Boolean(error)));field._comboInput?.setAttribute('aria-invalid',String(Boolean(error)));if(error&&!invalid)invalid=field;
  });
  if(invalid){event.preventDefault();const target=invalid._comboInput||invalid;target.scrollIntoView({block:'center',behavior:'smooth'});target.focus({preventScroll:true});return;}
  if(form.dataset.confirmed!=='true') {
   event.preventDefault();
   let dlg=document.getElementById('checkout-confirm-dialog');
   if(!dlg){
    dlg=document.createElement('dialog');
    dlg.id='checkout-confirm-dialog';
    dlg.style.cssText='border:none;border-radius:12px;padding:1.5rem;max-width:420px;width:90%;box-shadow:0 12px 32px rgba(0,0,0,0.2);';
    dlg.innerHTML='<h3 style="font-size:1.15rem;font-weight:700;margin:0 0 .5rem;">Xác nhận đặt hàng</h3><p id="checkout-confirm-msg" style="color:#4b5563;margin:0 0 1.25rem;"></p><div style="display:flex;justify-content:flex-end;gap:.5rem;"><button type="button" class="btn btn-outline-secondary" data-co-cancel>Hủy</button><button type="button" class="btn btn-primary" data-co-accept>Xác nhận đặt hàng</button></div>';
    document.body.appendChild(dlg);
    dlg.querySelector('[data-co-cancel]').addEventListener('click',()=>dlg.close());
    dlg.querySelector('[data-co-accept]').addEventListener('click',()=>{
     dlg.close();
     form.dataset.confirmed='true';
     form.dataset.submitting='true';form.setAttribute('aria-busy','true');text('[data-order-button-label]','Đang xử lý…');lock();
     form.submit();
    });
   }
   const totalText=form.querySelector('[data-total]')?.textContent||'';
   dlg.querySelector('#checkout-confirm-msg').textContent='Bạn có chắc chắn muốn đặt đơn hàng này'+(totalText?' với tổng thanh toán '+totalText:'')+'?';
   dlg.showModal();
   return;
  }
  form.dataset.submitting='true';form.setAttribute('aria-busy','true');text('[data-order-button-label]','Đang xử lý…');lock();
 });
 window.addEventListener('pageshow',()=>{delete form.dataset.submitting;form.removeAttribute('aria-busy');text('[data-order-button-label]','Đặt hàng');lock();});
 form.querySelectorAll('[aria-invalid=true],.field-error:not(:empty)').forEach(el=>{if(el.classList.contains('field-error')&&el.textContent.trim()){const id=el.id;const field=form.querySelector('[aria-describedby="'+id+'"]');field?.setAttribute('aria-invalid','true');}});
 renderInlineVouchers();
 if(!blocked){
  preview(voucher.value);
 }else lock();
 window.addEventListener('shop:stock-update',()=>{if(!blocked&&!form.dataset.submitting)schedule();});
})();
