import { RoomDraft, RoomDrafts, capacityError } from './room-draft';
import { newType } from './rooms';

describe('Physical room batches',()=>{
  it('preserves each limit after individual adjustments with the steppers',()=>{
    const type=newType(), draft=new RoomDraft(type);
    draft.limit('adults',1);
    draft.limit('occupancy',3);
    expect([type.adults,type.children]).toEqual([1,3]);
    draft.limit('children',2);
    draft.limit('occupancy',4);
    expect([type.adults,type.children]).toEqual([1,2]);
  });

  it('preserves padding, trims floors and resets only the completed batch',()=>{
    const type=newType(), draft=new RoomDraft(type);
    draft.start='009';
    draft.floor=' First ';
    draft.count=3;
    expect(draft.range).toBe('009..011');
    draft.switchMode(true);
    expect(draft.manual).toBe(false);
    expect(draft.error).toContain('Clear entry');
    draft.add([type]);
    expect(type.rooms).toEqual(['009','010','011'].map(number=>({number,floor:'First'})));
    expect(draft.pending).toBe(false);
    draft.start='012';
    expect(draft.range).toBe('012');
    draft.add([type]);
    expect(type.rooms.at(-1)).toEqual({number:'012',floor:''});
  });

  it('rejects invalid counts, malformed numbers and oversized ranges without partial changes',()=>{
    const type=newType(), draft=new RoomDraft(type);
    for(const [start,count] of [['101',0],['101',501],['101',1.5],['999999999',2],['A-101',3],['',1]] as const){
      draft.start=start;
      draft.count=count;
      draft.add([type]);
      expect(draft.error).toBeTruthy();
      expect(type.rooms).toHaveLength(0);
    }
    draft.start='100';
    draft.count=500;
    draft.add([type]);
    expect(type.rooms).toHaveLength(500);
    draft.switchMode(true);
    draft.custom=Array.from({length:501},(_,i)=>'A'+i).join(',');
    draft.add([type]);
    expect(draft.error).toContain('500');
    expect(type.rooms).toHaveLength(500);
  });

  it('checks all types before adding, then allows reuse after removal',()=>{
    const first=newType(), second=newType();
    first.rooms.push({number:'102'});
    const drafts=new RoomDrafts(), draft=drafts.get(second);
    draft.start='101';
    draft.count=2;
    draft.add([first,second]);
    expect(draft.error).toContain('102');
    expect(second.rooms).toEqual([]);
    first.rooms.pop();
    drafts.get(second).add([first,second]);
    expect(second.rooms.map(room=>room.number)).toEqual(['101','102']);
    draft.switchMode(true);
    draft.custom='G01, g01';
    draft.add([first,second]);
    expect(draft.error).toContain('already used');
    draft.clear();
    expect(draft.pending).toBe(false);
  });

  it('follows the total until a limit is edited, including intentional equal limits',()=>{
    const type=newType(), draft=new RoomDraft(type);
    draft.occupancy(4);
    expect([type.adults,type.children]).toEqual([4,4]);
    type.children=2;
    draft.childrenEdited=true;
    draft.occupancy(2);
    draft.occupancy(5);
    expect([type.adults,type.children]).toEqual([5,2]);
    type.adults=3;
    draft.adultsEdited=true;
    draft.occupancy(2);
    expect(capacityError(type)).toContain('at most 2');
    expect(type.adults).toBe(3);
    draft.occupancy(4);
    expect(capacityError(type)).toBe('');
    expect(capacityError({...type,occupancy:0})).toContain('at least 1');
    expect(capacityError({...type,children:1.5})).toContain('whole');
    expect(capacityError({...type,adults:-1})).toContain('whole');
    expect(capacityError({...type,adults:0,children:2})).toBe('');
  });

  it('preserves existing limits when correcting a listing',()=>{
    const type={...newType(),rooms:[{number:'001'}]};
    const draft=new RoomDraft(type);
    draft.occupancy(6);
    expect([type.adults,type.children]).toEqual([2,2]);
  });
});
