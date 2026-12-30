import { Injectable } from '@angular/core';
import { CheckoutOrder, Evidence } from '../../api';

type Result = {razorpay_order_id:string;razorpay_payment_id:string;razorpay_signature:string};
type CheckoutWindow = Window & {Razorpay?:new (options:Record<string,unknown>)=>{open():void}};

@Injectable({providedIn:'root'})
export class RazorpayCheckout {
  private loading?:Promise<void>;

  private async load(){
    if((window as CheckoutWindow).Razorpay) return;
    this.loading??=new Promise<void>((resolve,reject)=>{
      const script=document.createElement('script');
      script.src='https://checkout.razorpay.com/v1/checkout.js';
      const timeout=setTimeout(()=>{ script.remove(); reject(new Error('Checkout timed out')); },15000);
      script.onload=()=>{ clearTimeout(timeout); resolve(); };
      script.onerror=()=>{ clearTimeout(timeout); script.remove(); reject(new Error('Checkout unavailable')); };
      document.head.appendChild(script);
    }).finally(()=>this.loading=undefined);
    return this.loading;
  }

  async open(order:CheckoutOrder):Promise<Evidence|null>{
    if(!order.keyId?.startsWith('rzp_test_') || !order.orderId || !order.amountPaise)
      throw new Error('Invalid test order');
    await this.load();
    const Checkout=(window as CheckoutWindow).Razorpay;
    if(!Checkout) throw new Error('Checkout unavailable');
    return new Promise((resolve)=>{
      new Checkout({
        key:order.keyId,order_id:order.orderId,amount:order.amountPaise,currency:'INR',name:'StayInn',
        description:'Room reservation',retry:{enabled:false},
        modal:{ondismiss:()=>resolve(null)},
        handler:(result:Result)=>resolve({orderId:result.razorpay_order_id,
          paymentId:result.razorpay_payment_id,signature:result.razorpay_signature})
      }).open();
    });
  }
}
