import { createSlice } from "@reduxjs/toolkit";

const initialState = {
    activePositions: [
        {id:'1' , symbol:'NIFTY50' , qty: 50,entry: 21500 , current: 21500,pnl: 0}
    ],
    totalPnl: 0,
};

const tradingSlice = createSlice({
    name: 'trading',
    initialState,
    reducers: {
        addSimulatedTrade: (state) => {
            const newSymbol = `STOCK_${Math.floor(Math.random() * 100)}`;
            const newTrade = {
                id: Date.now().toString(),
                symbol: newSymbol,
                qty: 10,
                entry: 1000,
                pnl: 500
            };
            state.activePositions.push(newTrade);
            state.totalPnl += newTrade.pnl;

        },
        updateMarketPrices: (state) => {
            state.activePositions = state.activePositions.map( pos => {
                const priceChange = Math.floor(Math.random() * 21) - 10;
                const newCurrent = pos.current + priceChange;
                const newPnl = (newCurrent - pos.entry) * pos.qty;
                return {...pos , current: newCurrent,pnl: newPnl };



            });
            state.totalPnl = state.activePositions.reduce((sum , pos) => sum + pos.pnl,0);
        }
    },

});

export const { addSimulatedTrade, updateMarketPrices } = tradingSlice.actions;
export default tradingSlice.reducer;
