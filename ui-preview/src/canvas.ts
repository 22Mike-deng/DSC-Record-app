import { useEffect, useState } from "react";

const hostTokens = {
  bg: { editor: "#F3F4F8", elevated: "#FFFFFF" },
  text: { primary: "#191C2D", secondary: "#767C92" },
  stroke: { tertiary: "#E9EBF3" },
  fill: { tertiary: "#F0F2F8" },
  accent: { control: "#6558E8" },
};

export function useHostTheme() {
  return { tokens: hostTokens };
}

export function useCanvasState<T>(key: string, defaultValue: T) {
  const [state, setState] = useState<T>(() => {
    try {
      const saved = localStorage.getItem(key);
      return saved ? (JSON.parse(saved) as T) : defaultValue;
    } catch {
      return defaultValue;
    }
  });

  useEffect(() => {
    localStorage.setItem(key, JSON.stringify(state));
  }, [key, state]);

  return [state, setState] as const;
}
