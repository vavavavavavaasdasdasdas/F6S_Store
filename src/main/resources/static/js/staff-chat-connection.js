// File JavaScript xử lý tương tác giao diện: staff-chat-connection.js
(() => {
 'use strict';
 if(!document.body.classList.contains('admin-body'))return;
 // Xử lý chức năng csrf
 const csrf=()=>document.querySelector('meta[name=_csrf]')?.content;
 // Xử lý chức năng request
 async function request(path,{method='GET',body,signal}={}){const headers={Accept:'application/json'};if(method!=='GET'){headers['X-CSRF-TOKEN']=csrf();if(!(body instanceof FormData))headers['Content-Type']='application/json';}const response=await fetch(path,{method,headers,signal,credentials:'same-origin',body:body instanceof FormData?body:body==null?undefined:JSON.stringify(body)});let data;try{data=await response.json();}catch{data={};}if(!response.ok){const error=Error(data.message||'Chưa thực hiện được thao tác chat. Vui lòng thử lại.');error.status=response.status;throw error;}return data;}
 let connected=false,lastCount=null,polling=false;const soundKey='f6s_staff_chat_sound',setting=()=>localStorage.getItem(soundKey)==='on';let audio;
 // Xử lý chức năng sound
 function sound(){try{audio??=new(window.AudioContext||window.webkitAudioContext)();const oscillator=audio.createOscillator(),volume=audio.createGain();oscillator.frequency.value=660;volume.gain.value=.05;oscillator.connect(volume);volume.connect(audio.destination);oscillator.start();oscillator.stop(audio.currentTime+.15);}catch{}}
 // Cập nhật trạng thái status
 function status(){document.querySelectorAll('[data-staff-connection]').forEach(el=>el.textContent=connected?'Đã kết nối trực tiếp':'Kết nối dự phòng, cập nhật mỗi 5 giây.');}
 // Xử lý chức năng counts
 async function counts(){try{const c=await request('/admin/chat/api/counts'),n=Number(c.unreadMessages);document.querySelectorAll('[data-staff-chat-badge]').forEach(el=>{el.textContent=n>99?'99+':n;el.hidden=n===0;});document.querySelectorAll('[data-group-chat-badge]').forEach(el=>{el.textContent=n>99?'99+':n;const p=el.closest('.admin-nav-accordion');el.hidden=(n===0||(p&&p.open));});if(document.querySelector('[data-staff-chat]'))document.title=(n?'('+n+') ':'')+'Chat với khách | F6S Store';if(lastCount!==null&&n>lastCount){if(setting())sound();if(document.hidden&&'Notification'in window&&Notification.permission==='granted'){const notification=new Notification('Tin nhắn mới - F6S Store',{body:'Khách hàng đang cần cửa hàng hỗ trợ.'});notification.onclick=()=>{window.focus();location.assign('/admin/chat');};}}lastCount=n;return c;}catch{status();}}
 const client=new StompJs.Client({webSocketFactory:()=>new SockJS('/ws/support'),connectHeaders:{'X-CSRF-TOKEN':csrf()},debug:()=>{},reconnectDelay:1000,maxReconnectDelay:30000,reconnectTimeMode:StompJs.ReconnectionTimeMode.EXPONENTIAL,connectionTimeout:8000,onConnect:()=>{connected=true;status();client.subscribe('/topic/support-staff',m=>{try{const event=JSON.parse(m.body);counts();document.dispatchEvent(new CustomEvent('staff-chat:change',{detail:event}));}catch{}});counts();document.dispatchEvent(new CustomEvent('staff-chat:change',{detail:{type:'RECONNECT'}}));},onWebSocketClose:()=>{connected=false;status();},onWebSocketError:()=>{connected=false;status();},onStompError:()=>{connected=false;status();client.forceDisconnect();}});
 window.StaffChat={request,counts,client,connected:()=>connected,soundEnabled:setting,setSound(enabled){localStorage.setItem(soundKey,enabled?'on':'off');if(enabled){sound();audio?.resume();}}};
 client.activate();counts();status();setInterval(async()=>{if(!connected&&!polling){polling=true;await counts();document.dispatchEvent(new CustomEvent('staff-chat:change',{detail:{type:'POLL'}}));polling=false;}},5000);
})();
