import { Params, Router } from '@angular/router';
import type { Selection } from './picker';
import type { StayQuote } from '../../api';

export interface SavedStay {
  id:string;
  search:Params;
  selection:Selection;
  signature:string;
  total:string;
}

const key='stayinn.pendingStay';

export function signature(q:StayQuote) {
  return JSON.stringify([q.totalPrice,q.gst,q.rooms?.map(r=>[r.roomTypeId,r.totalPrice,r.gst,r.nights])]);
}

export function saveStay(stay:SavedStay) {
  const token=crypto.randomUUID();
  sessionStorage.setItem(key,JSON.stringify({token,until:Date.now()+30*60000,stay}));
  return token;
}

function pending(token:string|null,consume:boolean):SavedStay|null {
  if(!token) return null;
  try {
    const raw=sessionStorage.getItem(key);
    if(!raw) return null;
    const saved=JSON.parse(raw);
    if(saved.token!==token) return null;
    if(consume || saved.until<=Date.now()) sessionStorage.removeItem(key);
    const s:SavedStay=saved.stay;
    if(!(saved.until>Date.now()) || !/^[a-f0-9-]{36}$/i.test(s.id) ||
      !Array.isArray(s.selection.rooms) || !Array.isArray(s.selection.choices) ||
      s.selection.rooms.length!==s.selection.choices.length ||
      !Array.isArray(s.selection.amenities)) return null;
    return s;
  } catch { return null; }
}

export function resumeUrl(router:Router,token:string|null,guest:boolean) {
  const saved=pending(token,!guest);
  if(!saved || !guest) return null;
  return router.createUrlTree(['/hotels',saved.id],{queryParams:{...saved.search,resume:token}});
}

export function takeStay(token:string|null,id:string) {
  const saved=pending(token,true);
  return saved?.id===id?saved:null;
}
