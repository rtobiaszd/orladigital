/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./app/**/*.{js,ts,jsx,tsx,mdx}",
    "./components/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      colors: {
        orla: {
          navy: "#063B52",
          teal: "#007788",
          sun: "#E08200",
          sand: "#F5F6F2",
        },
      },
    },
  },
  plugins: [],
};
