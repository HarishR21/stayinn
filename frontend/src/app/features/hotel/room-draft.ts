import { UnitType } from '../../api';

export function capacityError(type:UnitType) {
  const total = type.occupancy;
  if (!total || !Number.isInteger(total) || total < 1) return 'Enter a whole maximum occupancy of at least 1.';
  if (![type.adults,type.children].every(n => Number.isInteger(n) && n >= 0))
    return 'Enter whole numbers of adults and children, starting at zero.';
  if (type.adults > total || type.children > total)
    return 'Each guest limit must be at most '+total+'. Adjust the limits or raise maximum occupancy.';
  return type.adults || type.children ? '' : 'Allow at least one adult or child.';
}

// Form-only state stays separate from the submitted listing, including on Back.
export class RoomDraft {
  manual = false;
  count = 1;
  start = '';
  custom = '';
  floor = '';
  error = '';
  adultsEdited = false;
  childrenEdited = false;

  constructor(private type:UnitType) {
    // Existing limits may be intentional even when equal to the total.
    this.adultsEdited = this.childrenEdited = type.rooms.length > 0;
  }

  limit(key:'occupancy'|'adults'|'children',value:number) {
    if (key==='occupancy') return this.occupancy(value);
    this.type[key]=value;
    if (key==='adults') this.adultsEdited=true;
    else this.childrenEdited=true;
  }

  occupancy(total:number) {
    this.type.occupancy = total;
    if (!this.adultsEdited) this.type.adults = total;
    if (!this.childrenEdited) this.type.children = total;
  }

  switchMode(manual:boolean) {
    if (this.manual === manual) return;
    if (this.pending) {
      this.error = 'Choose Add rooms or Clear entry before switching numbering methods.';
      return;
    }
    this.manual = manual;
    this.error = '';
  }

  get pending() {
    return this.manual ? !!this.custom.trim() : !!this.start.trim() || this.count !== 1;
  }

  get range() {
    const first = this.start.trim();
    if (!/^\d{1,9}$/.test(first) || !Number.isInteger(this.count) || this.count < 1 || this.count > 500)
      return '';
    const last = Number(first) + this.count - 1;
    if (last > 999999999) return '';
    return this.count === 1 ? first : first+'..'+String(last).padStart(first.length,'0');
  }

  add(types:UnitType[]) {
    const input = this.manual ? this.custom : this.range;
    if (!input.trim()) {
      this.error = this.manual ? 'Enter the room numbers to add.' :
        'Enter a starting number and a count of 1–500. Generated numbers may have up to nine digits.';
      return;
    }
    const used = new Set(types.flatMap(t => t.rooms.map(r => r.number.toUpperCase())));
    const numbers:string[] = [];
    for (const part of input.split(',')) {
      const value = part.trim();
      const range = /^(\d{1,9})\.\.(\d{1,9})$/.exec(value);
      if (range) {
        const first = Number(range[1]), last = Number(range[2]);
        if (last < first || numbers.length + last - first >= 500) {
          this.error = 'Use an ascending range and add up to 500 rooms at a time.';
          return;
        }
        for (let i=first; i<=last; i++) numbers.push(String(i).padStart(range[1].length,'0'));
      } else numbers.push(value);
      if (numbers.length > 500) {
        this.error = 'Add up to 500 rooms at a time.';
        return;
      }
    }
    for (const number of numbers) {
      if (number.length > 40 || !/^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*$/.test(number)) {
        this.error = 'Use up to 40 letters, digits or internal hyphens per room number.';
        return;
      }
      if (used.has(number.toUpperCase())) {
        this.error = 'Room '+number+' is already used. Each room needs a unique number across the hotel.';
        return;
      }
      used.add(number.toUpperCase());
    }
    this.type.rooms.push(...numbers.map(number => ({number, floor:this.floor.trim()})));
    this.clear();
  }

  clear() {
    this.error = this.start = this.custom = this.floor = '';
    this.count = 1;
  }
}

export class RoomDrafts {
  private entries = new WeakMap<UnitType,RoomDraft>();

  get(type:UnitType) {
    let draft = this.entries.get(type);
    if (!draft) {
      draft = new RoomDraft(type);
      this.entries.set(type,draft);
    }
    return draft;
  }
}
