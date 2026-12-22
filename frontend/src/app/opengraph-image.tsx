import { ImageResponse } from "next/og";

export const alt = "CafeMatch: not the best café, your café, right now.";
export const size = { width: 1200, height: 630 };
export const contentType = "image/png";

export default function OpengraphImage() {
  return new ImageResponse(
    (
      <div
        style={{
          width: "100%",
          height: "100%",
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          padding: "72px 80px",
          background: "radial-gradient(circle at 85% 20%, rgba(201,138,58,0.35), #150e0a 55%)",
          color: "#f3e9da",
        }}
      >
        <div style={{ display: "flex", flexDirection: "column", maxWidth: 640 }}>
          <div style={{ display: "flex", fontSize: 24, letterSpacing: 4, color: "#bfae98" }}>CAFEMATCH</div>
          <div style={{ display: "flex", flexDirection: "column", marginTop: 28, fontSize: 76, lineHeight: 1.05 }}>
            <span>Not the best café.</span>
            <span style={{ color: "#c98a3a", fontStyle: "italic" }}>Your café,</span>
            <span>right now.</span>
          </div>
          <div style={{ display: "flex", marginTop: 32, fontSize: 26, color: "#bfae98", lineHeight: 1.4 }}>
            Describe how you feel. Get real cafés nearby and the reasons each one fits.
          </div>
        </div>

        <div
          style={{
            display: "flex",
            flexDirection: "column",
            width: 360,
            padding: 32,
            borderRadius: 16,
            background: "#fffbf5",
            color: "#21160f",
            transform: "rotate(-2deg)",
            boxShadow: "0 30px 60px rgba(0,0,0,0.45)",
          }}
        >
          <div style={{ display: "flex", fontSize: 16, letterSpacing: 2, color: "#8a5a1c" }}>YOUR MATCH</div>
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-end", marginTop: 12 }}>
            <span style={{ fontSize: 34 }}>A quiet corner</span>
            <span style={{ fontSize: 54, color: "#8a5a1c" }}>92%</span>
          </div>
          <div style={{ display: "flex", height: 1, background: "#e6dccd", margin: "20px 0" }} />
          {["450 m away · 7 min walk", "Fits a 500 taka budget", "Reviews say it's quiet"].map((line) => (
            <div key={line} style={{ display: "flex", alignItems: "center", fontSize: 20, marginTop: 10, color: "#6b5b4e" }}>
              <div style={{ display: "flex", width: 10, height: 10, borderRadius: 5, background: "#c98a3a", marginRight: 14 }} />
              {line}
            </div>
          ))}
        </div>
      </div>
    ),
    size,
  );
}
