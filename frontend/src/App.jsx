import './App.css'
import { Route, Routes } from 'react-router-dom'
import MatchListingPage from './pages/MatchListingPage'
import MatchScoreboardPage from './pages/MatchScoreboardPage'

function App() {
  return (
    <Routes>
      <Route path="/" element={<MatchListingPage />} />
      <Route path="/matches/:matchId" element={<MatchScoreboardPage />} />
      <Route path="*" element={<MatchListingPage />} />
    </Routes>
  )
}

export default App
