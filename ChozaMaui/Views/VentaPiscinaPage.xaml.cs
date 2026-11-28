using ChozaMaui.ViewModels;

namespace ChozaMaui.Views;

public partial class VentaPiscinaPage : ContentPage
{
    private readonly VentaPiscinaViewModel _vm;

    public VentaPiscinaPage(VentaPiscinaViewModel vm)
    {
        InitializeComponent();
        _vm = vm;
        BindingContext = vm;
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        await _vm.CargarSiEsNecesarioAsync();
    }
}
