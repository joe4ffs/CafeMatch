import { Hero } from "@/components/home/hero";
import { Honesty } from "@/components/home/honesty";
import { MoodCta } from "@/components/home/mood-cta";
import { Story } from "@/components/home/story";

// Design rules: design-system/cafematch/MASTER.md and pages/home.md
export default function Home() {
  return (
    <>
      <Hero />
      <Story />
      <Honesty />
      <MoodCta />
    </>
  );
}
