/* Browser-only demo API. Data lives in this browser and is not sent to the Java console app. */
const DemoApi = (() => {
  const KEY = 'tpf-demo-data';
  const LOCATIONS = ['College', 'Town', 'Clock Tower', 'Royal Campus Hub', 'Main Gate'];
  const read = () => {
    try { return JSON.parse(localStorage.getItem(KEY)) || { users: [], groups: [] }; }
    catch { return { users: [], groups: [] }; }
  };
  const write = data => localStorage.setItem(KEY, JSON.stringify(data));
  const id = prefix => `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;
  const bodyOf = opts => { try { return JSON.parse(opts.body || '{}'); } catch { return {}; } };
  const publicUser = u => ({ id: u.id, name: u.name, contact: u.contact, programme: u.programme,
    year: u.year, gender: u.gender, institution: u.institution, photo: u.photo || '',
    alerts: u.alerts !== false, autoAlert: u.autoAlert !== false, coPassenger: u.coPassenger || 'coed' });
  function current(data) {
    const token = Auth.token;
    const user = data.users.find(u => u.id === token);
    if (!user) throw new Error('Please sign in to continue.');
    return user;
  }
  const seatsUsed = g => g.members.reduce((n, m) => n + m.passengers, 0);
  const seatsLeft = g => Math.max(0, g.capacity - seatsUsed(g));
  const compatible = (g, q) => g.status === 'WAITING' && (!q.type || g.type !== q.type) &&
    g.pickup.trim().toLowerCase() === q.pickup.trim().toLowerCase() &&
    g.destination.trim().toLowerCase() === q.destination.trim().toLowerCase() && g.date === q.date &&
    Math.abs((Date.parse(`1970-01-01T${g.time}:00Z`) - Date.parse(`1970-01-01T${q.time}:00Z`)) / 60000) <= 45;
  function memberView(m, user, canSeeContacts) {
    const u = user || { name: 'Former member', contact: '' };
    return { name: u.name, passengers: m.passengers, you: u.id === currentUserId, contact: canSeeContacts ? u.contact : '' };
  }
  let currentUserId = '';
  function groupView(g, data, user) {
    currentUserId = user.id;
    const owner = data.users.find(u => u.id === g.ownerId) || { name: 'Taxi provider', id: '' };
    const mine = g.members.some(m => m.userId === user.id);
    return { id: g.id, groupId: g.id, type: g.type, pickup: g.pickup, destination: g.destination,
      date: g.date, time: g.time, capacity: g.capacity, seatsLeft: seatsLeft(g), taken: seatsUsed(g),
      owner: owner.name, ownerVerified: false, perSeat: 0, isMember: mine,
      members: g.members.map(m => memberView(m, data.users.find(u => u.id === m.userId), mine)) };
  }
  function needUser(data) { return current(data); }
  function addNotification(user, text) {
    user.notifications ||= [];
    user.notifications.unshift({ id: id('n'), text, at: new Date().toLocaleString(), read: false });
  }

  async function request(path, opts = {}) {
    const method = (opts.method || 'GET').toUpperCase();
    const url = new URL(path, location.origin);
    const route = url.pathname.replace(/^\/api\/?/, '').replace(/\/$/, '');
    const parts = route.split('/').filter(Boolean);
    const body = bodyOf(opts);
    const data = read();

    if (route === 'locations' && method === 'GET') return { locations: LOCATIONS };
    if (route === 'register' && method === 'POST') {
      const name = String(body.name || '').trim(), contact = String(body.contact || '').trim();
      if (!name || !contact || String(body.password || '').length < 6) throw new Error('Enter your name, student ID or email, and a password of at least 6 characters.');
      if (data.users.some(u => u.contact.toLowerCase() === contact.toLowerCase())) throw new Error('That student ID or email is already registered.');
      const user = { id: id('u'), name, contact, password: body.password, programme: body.programme || '',
        year: Number(body.year) || 0, gender: body.gender || '', institution: 'Royal University of Bhutan',
        alerts: true, autoAlert: true, coPassenger: 'coed', notifications: [] };
      data.users.push(user); write(data); return { token: user.id, user: publicUser(user) };
    }
    if (route === 'login' && method === 'POST') {
      const user = data.users.find(u => u.contact.toLowerCase() === String(body.contact || '').trim().toLowerCase() && u.password === body.password);
      if (!user) throw new Error('Student ID/email or password is incorrect.');
      return { token: user.id, user: publicUser(user) };
    }
    if (route === 'me' && method === 'GET') return { user: publicUser(needUser(data)) };
    if (route === 'logout' && method === 'POST') return { ok: true };
    if (route === 'notifications' && method === 'GET') return { notifications: needUser(data).notifications || [] };
    if (route === 'notifications/read' && method === 'POST') {
      const user = needUser(data); (user.notifications || []).forEach(n => n.read = true); write(data); return { ok: true };
    }
    if (route === 'me/preferences' && method === 'PUT') {
      const user = needUser(data); Object.assign(user, body); write(data); return { user: publicUser(user) };
    }
    if (route === 'me/password' && method === 'POST') {
      const user = needUser(data);
      if (user.password !== body.current) throw new Error('Current password is incorrect.');
      if (String(body.next || '').length < 6) throw new Error('New password must be at least 6 characters.');
      user.password = body.next; write(data); return { ok: true };
    }
    if (route === 'me/photo' && method === 'POST') {
      const user = needUser(data); user.photo = body.photo || ''; write(data); return { user: publicUser(user) };
    }

    if (parts[0] === 'groups' && parts.length === 1 && method === 'GET') {
      const user = needUser(data), p = url.searchParams;
      let groups = data.groups.filter(g => compatible(g, { type: p.get('type') || '', pickup: p.get('pickup') || '',
        destination: p.get('destination') || '', date: p.get('date') || '', time: p.get('time') || '00:00' }) &&
        g.ownerId !== user.id && seatsLeft(g) >= (Number(p.get('seats')) || 1) &&
        (user.coPassenger === 'coed' || g.members.every(m => {
          const member = data.users.find(u => u.id === m.userId);
          return member && member.gender === (user.coPassenger === 'women' ? 'female' : 'male');
        })));
      const sort = p.get('sort');
      if (sort === 'match' && p.get('time')) {
        const distance = t => Math.abs((Date.parse(`1970-01-01T${t}:00Z`) - Date.parse(`1970-01-01T${p.get('time')}:00Z`)) / 60000);
        groups.sort((a, b) => distance(a.time) - distance(b.time));
      }
      else if (sort === 'dest') groups.sort((a, b) => a.destination.localeCompare(b.destination));
      else groups.sort((a, b) => a.time.localeCompare(b.time));
      return { groups: groups.map(g => groupView(g, data, user)) };
    }
    if (parts[0] === 'groups' && parts.length === 1 && method === 'POST') {
      const user = needUser(data), type = body.type === 'taxi' ? 'taxi' : 'looking';
      const pickup = String(body.pickup || '').trim(), destination = String(body.destination || '').trim();
      const date = String(body.date || ''), time = String(body.time || '');
      const seats = Number(body.seats);
      if (!LOCATIONS.includes(pickup) || !LOCATIONS.includes(destination) || pickup === destination) throw new Error('Choose a valid pickup and destination.');
      if (!/^\d{4}-\d\d-\d\d$/.test(date) || !/^\d\d:\d\d$/.test(time) || date < new Date().toISOString().slice(0, 10)) throw new Error('Choose a valid future travel date and time.');
      if (!Number.isInteger(seats) || seats < 1 || seats > 3) throw new Error('Choose between 1 and 3 seats.');
      const g = { id: id('g'), ownerId: user.id, type, pickup, destination, date, time, capacity: type === 'taxi' ? seats : 4, status: 'WAITING',
        members: [{ userId: user.id, passengers: type === 'looking' ? seats : 0 }] };
      data.groups.push(g); write(data); return { group: groupView(g, data, user) };
    }
    if (parts[0] === 'groups' && parts.length === 2 && method === 'GET') {
      const user = needUser(data), group = data.groups.find(g => g.id === parts[1]);
      if (!group) throw new Error('Ride not found.');
      return { group: groupView(group, data, user) };
    }
    if (parts[0] === 'groups' && parts[2] === 'join' && method === 'POST') {
      const user = needUser(data), group = data.groups.find(g => g.id === parts[1]);
      const passengers = Number(body.passengers) || 1;
      if (!group || group.status !== 'WAITING') throw new Error('This ride is no longer available.');
      if (group.ownerId === user.id || group.members.some(m => m.userId === user.id)) throw new Error('You are already part of this ride.');
      if (!Number.isInteger(passengers) || passengers < 1 || passengers > seatsLeft(group)) throw new Error('Not enough seats are available.');
      if (group.members.some(m => m.userId === user.id)) throw new Error('You are already in this ride.');
      group.members.push({ userId: user.id, passengers });
      if (seatsLeft(group) === 0) group.status = 'GROUPED';
      addNotification(data.users.find(u => u.id === group.ownerId), `${user.name} joined your ride.`);
      write(data); return { group: groupView(group, data, user) };
    }

    if (route === 'requests' && method === 'GET') {
      const user = needUser(data), active = [], history = [];
      data.groups.forEach(g => {
        const m = g.members.find(x => x.userId === user.id); if (!m) return;
        const row = { id: g.id, groupId: g.id, pickup: g.pickup, destination: g.destination, date: g.date, time: g.time,
          capacity: g.capacity, seatsLeft: seatsLeft(g), taken: seatsUsed(g), share: 0, passengers: m.passengers,
          isOwner: g.ownerId === user.id, members: groupView(g, data, user).members };
        if (g.status === 'CANCELLED') history.push({ ...row, status: 'Cancelled' }); else active.push(row);
      });
      return { active, history };
    }
    if (parts[0] === 'requests' && parts.length === 2 && method === 'DELETE') {
      const user = needUser(data), g = data.groups.find(x => x.id === parts[1]); if (!g) throw new Error('Request not found.');
      if (g.ownerId === user.id) {
        g.status = 'CANCELLED';
        g.members.forEach(m => { const other = data.users.find(u => u.id === m.userId); if (other && other.id !== user.id) addNotification(other, 'A ride you joined was cancelled.'); });
      } else {
        g.members = g.members.filter(m => m.userId !== user.id);
        if (g.status === 'GROUPED' && seatsLeft(g) > 0) g.status = 'WAITING';
      }
      write(data); return { ok: true };
    }
    if (parts[0] === 'requests' && parts.length === 2 && method === 'PUT') {
      const user = needUser(data), g = data.groups.find(x => x.id === parts[1]); if (!g) throw new Error('Request not found.');
      const member = g.members.find(m => m.userId === user.id); if (!member) throw new Error('Request not found.');
      if (body.time && g.ownerId === user.id) g.time = body.time;
      if (body.passengers !== undefined) {
        const n = Number(body.passengers), otherSeats = seatsUsed(g) - member.passengers;
        if (!Number.isInteger(n) || n < 1 || otherSeats + n > g.capacity) throw new Error('Requested seats exceed the available taxi capacity.');
        member.passengers = n;
      }
      write(data); return { group: groupView(g, data, user) };
    }
    throw new Error(`This demo does not support ${method} /api/${route || ''}.`);
  }
  return { request };
})();
