// Paths use a shared 24px stroke grid.
const icons:Record<string,string>={
  dashboard:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  hotels:'M4 21V3h16v18M2 21h20M9 21v-5h6v5M8 7h2m4 0h2m-8 4h2m4 0h2',
  notifications:'M4 17h16l-2-4V9a6 6 0 0 0-12 0v4zM10 20q2 3 4 0',
  profile:'M8 7a4 4 0 1 0 8 0 4 4 0 1 0-8 0M4 21v-2a8 6 0 0 1 16 0v2',
  'front-desk':'M2 19h20M4 16a8 8 0 0 1 16 0zM12 8V5m-2 0h4',
  rooms:'M3 6v14m18 0v-8H3m0 5h18M6 12V8h5v4m2 0V8h5v4',
  availability:'M3 5h18v16H3zM7 3v4m10-4v4M3 10h18M7 14h2m4 0h3m-9 3h2',
  'hotel-submissions':'M3 20V4h15v6M7 8h6m-6 4h3m2 5 3 3 7-8',
  'partner-applications':'M5 4h14v17H5zM9 2h6v4H9zM9 11h6m-6 5h4',
  accounts:'M5 8a3 3 0 1 0 6 0 3 3 0 1 0-6 0M2 20a6 6 0 0 1 12 0M15 5a3 3 0 0 1 0 6m2 3q5 1 5 6',
  catalogs:'M12 22Q4 14 4 10a8 8 0 0 1 16 0q0 4-8 12M9 10a3 3 0 1 0 6 0 3 3 0 1 0-6 0',
  coupons:'M3 5h18v5a2 2 0 0 0 0 4v5H3v-5a2 2 0 0 0 0-4zM9 9v.2m6 6v.2M9 15l6-6',
  reports:'M3 3v18h18M8 16v-4m5 4V6m5 10V9',
  jobs:'M2 12a10 10 0 1 0 20 0 10 10 0 1 0-20 0M12 6v6l4 2',
};
export function icon(url:string){
  const key=url.split('/').pop()!;
  return icons[key] ?? (key==='overview'?icons['dashboard']:icons['hotels']);
}
