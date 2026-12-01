const http = require('http');

const data = JSON.stringify({
  employee_name: 'Juan Dela Cruz',
  status: 'Present'
});

const req = http.request({
  hostname: 'localhost',
  port: 3000,
  path: '/api/attendance',
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Content-Length': data.length
  }
}, (res) => {
  let responseData = '';
  res.on('data', (chunk) => { responseData += chunk; });
  res.on('end', () => {
    console.log('POST Response:', responseData);

    // Now perform GET request
    http.get('http://localhost:3000/api/attendance', (getRes) => {
      let getData = '';
      getRes.on('data', (chunk) => { getData += chunk; });
      getRes.on('end', () => {
        console.log('GET Response:', getData);
      });
    });
  });
});

req.on('error', (error) => {
  console.error('Error:', error);
});

req.write(data);
req.end();
