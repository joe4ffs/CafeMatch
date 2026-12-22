"use client";

/* The root layout itself failed, so no app styles are guaranteed: inline styles only. */
export default function GlobalError({ retry }: { error: Error & { digest?: string }; retry: () => void }) {
  return (
    <html lang="en">
      <body
        style={{
          margin: 0,
          minHeight: "100vh",
          display: "grid",
          placeItems: "center",
          background: "#150e0a",
          color: "#f3e9da",
          fontFamily: "Georgia, serif",
        }}
      >
        <main style={{ maxWidth: 480, padding: 24 }}>
          <h1 style={{ fontSize: 40, fontWeight: 400, margin: 0 }}>CafeMatch hit a problem.</h1>
          <p style={{ color: "#bfae98", fontFamily: "system-ui, sans-serif", lineHeight: 1.6 }}>
            Something went wrong while loading the app. Please try again.
          </p>
          <button
            type="button"
            onClick={retry}
            style={{
              marginTop: 16,
              padding: "12px 20px",
              border: 0,
              borderRadius: 8,
              background: "#c98a3a",
              color: "#150e0a",
              fontSize: 16,
              cursor: "pointer",
            }}
          >
            Try again
          </button>
        </main>
      </body>
    </html>
  );
}
