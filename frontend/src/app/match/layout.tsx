import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Find my café",
  description: "Describe the café you want in your own words, in English, Bangla or Banglish, and get matches with the reasons behind them.",
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return children;
}
