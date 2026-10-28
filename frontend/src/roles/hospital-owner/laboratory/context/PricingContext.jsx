import React,{createContext,useContext,useState} from 'react';
import {seed,localDate} from '../data/seed';
const Context=createContext(null);
export function PricingProvider({children}){
 const [items,setItems]=useState(seed);const [history,setHistory]=useState([]);const [scheduled,setScheduled]=useState([]);const [audit,setAudit]=useState([]);const [notifications,setNotifications]=useState([]);
 const log=(event,detail)=>{setAudit(a=>[{id:crypto.randomUUID(),event,detail,date:new Date().toISOString()},...a]);setNotifications(a=>[{id:crypto.randomUUID(),message:event+': '+detail,read:false},...a]);};
 const revise=(id,price,effective,reason)=>{const item=items.find(x=>x.id===id);if(!item)throw Error('Item not found');const amount=Number(price);if(price===''||!Number.isFinite(amount)||amount<0||!/^\d{4}-\d{2}-\d{2}$/.test(effective)||!reason?.trim())throw Error('Valid price, date and reason required');if(scheduled.some(x=>x.itemId===id&&x.effective===effective))throw Error('Revision already scheduled for that date');const next={...item,price:amount,effective,version:item.version+1};if(effective>localDate())setScheduled(a=>[{...next,id:crypto.randomUUID(),itemId:id,reason},...a]);else{if(item.price!==null)setHistory(a=>[{...item,id:crypto.randomUUID(),itemId:id,reason:'Superseded: '+reason},...a]);setItems(a=>a.map(x=>x.id===id?next:x));}log('Price revision',item.name+' · '+amount+' · '+effective);};
 const cancelScheduled=id=>{setScheduled(a=>a.filter(x=>x.id!==id));log('Scheduled revision cancelled',String(id));};
 return <Context.Provider value={{items,history,scheduled,audit,notifications,setNotifications,revise,cancelScheduled,log}}>{children}</Context.Provider>;
}
export const usePricing=()=>useContext(Context);
