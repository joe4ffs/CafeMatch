"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MotionConfig } from "framer-motion";
import { Suspense, useState } from "react";

import { AuthProvider } from "@/components/auth/auth-provider";
import { useTrackNavigation } from "@/hooks/use-go-back";

export function Providers({ children }: { children: React.ReactNode }) {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: { retry: 1, refetchOnWindowFocus: false },
        },
      }),
  );
  return (
    <QueryClientProvider client={queryClient}>
      {/* Honour the OS "reduce motion" setting for every motion component in the app. */}
      <MotionConfig reducedMotion="user">
        <AuthProvider>
          {/* useSearchParams needs a Suspense boundary for static pages */}
          <Suspense>
            <NavigationTracker />
          </Suspense>
          {children}
        </AuthProvider>
      </MotionConfig>
    </QueryClientProvider>
  );
}

function NavigationTracker() {
  useTrackNavigation();
  return null;
}
