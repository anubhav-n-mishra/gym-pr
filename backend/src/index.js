require("dotenv").config();
require('./lib/config').validateConfig();
const app = require("./app");

const PORT = process.env.PORT || 4000;

// '0.0.0.0' = accept connections from other devices on the network, not just this computer
app.listen(PORT, "0.0.0.0", () => {
  console.log(
    `gym-saas-backend listening on port ${PORT} (open to local network)`,
  );
});
