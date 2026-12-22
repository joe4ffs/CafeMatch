import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Cafés nearby",
  description: "Every café around you, closest first, with hours, price range and walking time.",
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return children;
}
