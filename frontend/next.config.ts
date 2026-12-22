import type { NextConfig } from "next";

// Spring Boot backend. The browser only ever talks to Next.js; /api/* is proxied
// server-side, so no CORS setup is needed and no API keys reach the client.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
};

export default nextConfig;
