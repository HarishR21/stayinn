import { TestBed } from '@angular/core/testing';
import { GuestForm } from './guest-form';

describe('Guest registration', () => {
  it('accepts exactly ten digits without a first digit restriction', () => {
    const mobile = TestBed.createComponent(GuestForm).componentInstance.form.controls.mobile;
    for (const value of ['123','12345678901','+911234567890','123456789x']) {
      mobile.setValue(value);
      expect(mobile.invalid).toBe(true);
    }
    mobile.setValue('0123456789');
    expect(mobile.valid).toBe(true);
  });
  it('submits valid values once and blocks repeats while busy', () => {
    const fixture = TestBed.createComponent(GuestForm);
    const guest = fixture.componentInstance;
    let submissions = 0;
    guest.submitted.subscribe(()=>submissions++);
    guest.submit();
    expect(submissions).toBe(0);
    const password = crypto.randomUUID()+'Aa1!';
    guest.form.setValue({fullName:'Guest',email:'guest@example.test',mobile:'0123456789',password,confirmPassword:password});
    guest.submit();
    fixture.componentRef.setInput('busy',true);
    guest.submit();
    expect(submissions).toBe(1);
  });

  it('requires matching, strong passwords', () => {
    const form = TestBed.createComponent(GuestForm).componentInstance.form;
    form.controls.password.setValue('short');
    expect(form.controls.password.invalid).toBe(true);
    const value = 'A'.repeat(9)+'z7!';
    form.controls.password.setValue(value);
    expect(form.hasError('mismatch')).toBe(true);
    form.controls.confirmPassword.setValue(value);
    expect(form.hasError('mismatch')).toBe(false);
    expect(form.controls.password.valid).toBe(true);
  });
});
